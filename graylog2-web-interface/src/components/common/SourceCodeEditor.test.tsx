/*
 * Copyright (C) 2020 Graylog, Inc.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the Server Side Public License, version 1,
 * as published by MongoDB, Inc.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * Server Side Public License for more details.
 *
 * You should have received a copy of the Server Side Public License
 * along with this program. If not, see
 * <http://www.mongodb.com/licensing/server-side-public-license>.
 */
import * as React from 'react';
import { render, screen, waitFor, act } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';
import type AceEditor from 'react-ace';

import { removeUnbundledCommands } from './webpack-resolver';
import SourceCodeEditor from './SourceCodeEditor';

jest.mock('./webpack-resolver', () => ({ removeUnbundledCommands: jest.fn() }));

describe('SourceCodeEditor', () => {
  it('removes commands for modes, themes and key bindings which are not bundled', async () => {
    render(<SourceCodeEditor id="editor" value="" />);

    await waitFor(() => expect(removeUnbundledCommands).toHaveBeenCalled());
  });

  it('enables undo and redo according to the editing history', async () => {
    const editorRef = React.createRef<AceEditor>();
    render(<SourceCodeEditor id="editor" value="" innerRef={editorRef} />);

    const undoButton = await screen.findByRole('button', { name: /undo/i });
    const redoButton = screen.getByRole('button', { name: /redo/i });

    expect(undoButton).toBeDisabled();
    expect(redoButton).toBeDisabled();

    act(() => editorRef.current.editor.insert('foo'));

    await waitFor(() => expect(undoButton).toBeEnabled());

    expect(redoButton).toBeDisabled();

    await userEvent.click(undoButton);

    await waitFor(() => expect(redoButton).toBeEnabled());

    expect(undoButton).toBeDisabled();
  });

  it('disables the toolbar when read only', async () => {
    const editorRef = React.createRef<AceEditor>();
    render(<SourceCodeEditor id="editor" value="" innerRef={editorRef} readOnly />);

    act(() => editorRef.current.editor.session.insert({ row: 0, column: 0 }, 'foo'));

    expect(await screen.findByRole('button', { name: /undo/i })).toBeDisabled();
    expect(screen.getByRole('button', { name: /paste/i })).toBeDisabled();
  });
});
