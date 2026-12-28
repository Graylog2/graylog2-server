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
import { render, screen, waitFor, within } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import Widget from 'views/logic/widgets/Widget';
import { EMPTY_STATE_MAX_LENGTH } from 'views/logic/widgets/emptyState';
import { emptyAggregationResult, isEmptyAggregationResult } from 'views/logic/widgets/isEmptyResult';
import { usePluginExports } from 'views/test/testPlugins';

import EmptyStateModal from './EmptyStateModal';

// The real editor is backed by Ace, which does not expose its document through a textbox in jsdom.
jest.mock('views/hooks/useActiveQueryId', () => ({ __esModule: true, default: () => 'query-id' }));
jest.mock('views/hooks/useQueryFieldTypes', () => ({ __esModule: true, default: () => [] }));
jest.mock('views/components/widgets/WidgetVisualizationContent', () => ({
  __esModule: true,
  default: () => <span>visualization-component</span>,
}));

jest.mock('components/common/MarkdownEditor/BaseEditor', () => ({
  __esModule: true,
  default: ({ value, onChange }: { value: string; onChange: (value: string) => void }) => (
    <textarea aria-label="Empty state markdown" value={value} onChange={(e) => onChange(e.target.value)} />
  ),
}));

describe('EmptyStateModal', () => {
  usePluginExports({
    enterpriseWidgets: [
      {
        type: 'aggregation',
        displayName: 'Aggregation',
        visualizationComponent: () => null,
        editComponent: () => null,
        needsControlledHeight: () => true,
        searchTypes: () => [],
        isEmptyResult: isEmptyAggregationResult,
        emptyResult: emptyAggregationResult,
      },
    ],
  });

  const widgetWith = (initialText: string | undefined) => {
    const widget = Widget.builder().id('widget-id').type('aggregation').config({}).build();

    return initialText === undefined ? widget : widget.withEmptyState(initialText);
  };

  const renderSUT = ({ initialText = undefined, onSave = jest.fn(async () => {}), onClose = jest.fn() } = {}) => {
    render(<EmptyStateModal widget={widgetWith(initialText)} onSave={onSave} onClose={onClose} />);

    return { onSave, onClose };
  };

  beforeEach(() => {
    jest.clearAllMocks();
  });

  it('shows the current text in the editor', async () => {
    renderSUT({ initialText: 'Nothing *here*' });

    expect(await screen.findByLabelText('Empty state markdown')).toHaveValue('Nothing *here*');
  });

  it('previews the widget without data with the current text', async () => {
    renderSUT({ initialText: 'Nothing *here*' });

    const preview = await screen.findByTestId('empty-state-preview');

    expect(await within(preview).findByText('here')).toBeInTheDocument();
  });

  it('previews the visualization of the widget without data', async () => {
    renderSUT({ initialText: 'Nothing' });

    const preview = await screen.findByTestId('empty-state-preview');

    expect(await within(preview).findByText('visualization-component')).toBeInTheDocument();
  });

  it('updates the preview while the text is edited', async () => {
    renderSUT({ initialText: 'Old' });

    await userEvent.type(await screen.findByLabelText('Empty state markdown'), ' text');

    const preview = await screen.findByTestId('empty-state-preview');

    expect(await within(preview).findByText('Old text')).toBeInTheDocument();
  });

  it('previews the default message while the text is blank', async () => {
    renderSUT({ initialText: undefined });

    const preview = await screen.findByTestId('empty-state-preview');

    expect(await within(preview).findByText('No data found')).toBeInTheDocument();
  });

  it('saves the text and closes', async () => {
    const { onSave, onClose } = renderSUT({ initialText: 'Old' });

    await userEvent.type(await screen.findByLabelText('Empty state markdown'), '!');
    await userEvent.click(await screen.findByRole('button', { name: /save/i }));

    await waitFor(() => expect(onSave).toHaveBeenCalledWith('Old!'));
    await waitFor(() => expect(onClose).toHaveBeenCalled());
  });

  it('saves a blank text as undefined, which restores the default message', async () => {
    const { onSave } = renderSUT({ initialText: '   ' });

    await userEvent.click(await screen.findByRole('button', { name: /save/i }));

    await waitFor(() => expect(onSave).toHaveBeenCalledWith(undefined));
  });

  it('shows the error and stays open when saving fails', async () => {
    const onSave = jest.fn(async () => {
      throw new Error('Saving failed');
    });
    const { onClose } = renderSUT({ initialText: 'Old', onSave });

    await userEvent.click(await screen.findByRole('button', { name: /save/i }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Saving failed');
    expect(onClose).not.toHaveBeenCalled();
  });

  it('does not allow saving a text which is too long', async () => {
    renderSUT({ initialText: 'a'.repeat(EMPTY_STATE_MAX_LENGTH + 1) });

    expect(await screen.findByRole('alert')).toHaveTextContent(/must not be longer than 4000 characters/i);
    expect(screen.getByRole('button', { name: /save/i })).toBeDisabled();
  });
  describe('closing', () => {
    it('does not close when clicking outside of the modal, so unsaved text is not lost', async () => {
      const { onClose } = renderSUT({ initialText: 'Draft' });

      await screen.findByRole('dialog');

      // eslint-disable-next-line testing-library/no-node-access -- the backdrop has no role or text to query
      const overlay = document.querySelector('.mantine-Modal-overlay');

      expect(overlay).not.toBeNull();

      await userEvent.click(overlay);

      expect(onClose).not.toHaveBeenCalled();
      expect(screen.getByLabelText('Empty state markdown')).toHaveValue('Draft');
    });

    it('closes on escape', async () => {
      const { onClose } = renderSUT();

      await screen.findByRole('dialog');
      await userEvent.keyboard('{Escape}');

      await waitFor(() => expect(onClose).toHaveBeenCalled());
    });

    it('closes with the cancel button', async () => {
      const { onClose } = renderSUT();

      await userEvent.click(await screen.findByRole('button', { name: /cancel/i }));

      expect(onClose).toHaveBeenCalled();
    });
  });
});
