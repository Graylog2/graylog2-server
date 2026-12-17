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

import { useRuleFunctionDescriptors } from 'components/rules/hooks/useRules';
import { asMock } from 'helpers/mocking';

import { removeUnbundledCommands } from './webpack-resolver';
import SourceCodeEditor from './SourceCodeEditor';

jest.mock('./webpack-resolver', () => ({ removeUnbundledCommands: jest.fn() }));
jest.mock('components/rules/hooks/useRules', () => ({ useRuleFunctionDescriptors: jest.fn() }));

describe('SourceCodeEditor', () => {
  beforeEach(() => {
    asMock(useRuleFunctionDescriptors).mockReturnValue({ data: undefined } as ReturnType<
      typeof useRuleFunctionDescriptors
    >);
  });

  it('only loads rule functions in pipeline mode', () => {
    render(<SourceCodeEditor id="editor" value="" mode="markdown" />);

    expect(useRuleFunctionDescriptors).toHaveBeenCalledWith({ enabled: false });
  });

  it('uses the pipeline mode with the rule functions once they are loaded', async () => {
    asMock(useRuleFunctionDescriptors).mockReturnValue({
      data: [{ name: 'to_string' }, { name: 'set_field' }],
    } as ReturnType<typeof useRuleFunctionDescriptors>);
    const editorRef = React.createRef<AceEditor>();

    render(<SourceCodeEditor id="editor" value="" mode="pipeline" innerRef={editorRef} />);

    expect(useRuleFunctionDescriptors).toHaveBeenCalledWith({ enabled: true });

    // Needs the Ace global, which `SourceCodeEditor` loads.
    const { default: PipelineRulesMode } = await import('components/rules/mode-pipeline');

    await waitFor(() => expect(editorRef.current.editor.getSession().getMode()).toBeInstanceOf(PipelineRulesMode));
  });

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

  it('inserts pasted text as transformed by `transformPastedText`', async () => {
    const onChange = jest.fn();
    const editorRef = React.createRef<AceEditor>();
    render(
      <SourceCodeEditor
        id="editor"
        value=""
        onChange={onChange}
        innerRef={editorRef}
        transformPastedText={(text) => text.toUpperCase()}
      />,
    );

    await waitFor(() => expect(editorRef.current).toBeDefined());

    act(() => editorRef.current.editor.onPaste('pasted'));

    expect(onChange).toHaveBeenLastCalledWith('PASTED', expect.anything());
  });

  it('disables the toolbar when read only', async () => {
    const editorRef = React.createRef<AceEditor>();
    render(<SourceCodeEditor id="editor" value="" innerRef={editorRef} readOnly />);

    act(() => editorRef.current.editor.session.insert({ row: 0, column: 0 }, 'foo'));

    expect(await screen.findByRole('button', { name: /undo/i })).toBeDisabled();
    expect(screen.getByRole('button', { name: /paste/i })).toBeDisabled();
  });
});
