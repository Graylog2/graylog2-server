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
import { act, fireEvent, render, screen } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import { asMock } from 'helpers/mocking';
import Widget from 'views/logic/widgets/Widget';
import WidgetContext from 'views/components/contexts/WidgetContext';
import EmptyStatePreviewContext from 'views/components/contexts/EmptyStatePreviewContext';
import WidgetEditApplyAllChangesProvider from 'views/components/contexts/WidgetEditApplyAllChangesProvider';
import DisableSubmissionStateProvider from 'views/components/contexts/DisableSubmissionStateProvider';
import SaveOrCancelButtons from 'views/components/widgets/SaveOrCancelButtons';
import useViewsDispatch from 'views/stores/useViewsDispatch';
import { updateEmptyState } from 'views/logic/slices/widgetActions';
import { EMPTY_STATE_MAX_LENGTH } from 'views/logic/widgets/emptyState';

import EmptyStateConfiguration from './EmptyStateConfiguration';

jest.mock('views/stores/useViewsDispatch');

// The real editor is backed by Ace, which does not expose its document through a textbox in jsdom.
jest.mock('components/common/MarkdownEditor', () => ({
  ...jest.requireActual('components/common/MarkdownEditor'),
  MarkdownEditor: ({ value, onChange }: { value: string; onChange: (value: string) => void }) => (
    <textarea aria-label="Empty state markdown" value={value} onChange={(e) => onChange(e.target.value)} />
  ),
}));
jest.mock('views/logic/slices/widgetActions', () => ({
  ...jest.requireActual('views/logic/slices/widgetActions'),
  updateEmptyState: jest.fn(() => async () => {}),
}));

describe('EmptyStateConfiguration', () => {
  const dispatch = jest.fn();
  const widget = Widget.builder().id('w1').type('dummy').config({}).build().withEmptyState('Nothing *here*');

  type OnSubmit = (newWidget: Widget, hasChanges: boolean) => Promise<void>;

  // Mirrors the providers of `EditWidgetFrame`.
  const tree = (w: Widget, onSubmit: OnSubmit) => (
    <WidgetContext.Provider value={w}>
      <WidgetEditApplyAllChangesProvider widget={w} onSubmit={onSubmit}>
        <DisableSubmissionStateProvider>
          <>
            <EmptyStateConfiguration />
            <SaveOrCancelButtons onCancel={() => {}} />
          </>
        </DisableSubmissionStateProvider>
      </WidgetEditApplyAllChangesProvider>
    </WidgetContext.Provider>
  );

  const renderSUT = (w: Widget = widget, onSubmit: OnSubmit = jest.fn(() => Promise.resolve())) =>
    render(tree(w, onSubmit));

  const noTextWidget = widget.withEmptyState(undefined);
  const addSection = async () => userEvent.click(await screen.findByTitle('Add a Custom Empty State'));

  beforeEach(() => {
    jest.clearAllMocks();
    asMock(useViewsDispatch).mockReturnValue(dispatch);
  });

  it('is collapsed and offers to add the section when no text is configured', async () => {
    renderSUT(noTextWidget);

    await screen.findByText('Empty State');
    await screen.findByTitle('Add a Custom Empty State');

    expect(screen.queryByLabelText('Empty state markdown')).not.toBeInTheDocument();
  });

  it('shows the editor after the section was added', async () => {
    renderSUT(noTextWidget);
    await addSection();

    expect(await screen.findByLabelText('Empty state markdown')).toHaveValue('');
    expect(screen.queryByTitle('Add a Custom Empty State')).not.toBeInTheDocument();
  });

  it('shows the editor with the current text when a text is configured', async () => {
    renderSUT();

    expect(await screen.findByLabelText('Empty state markdown')).toHaveValue('Nothing *here*');
    expect(screen.queryByTitle('Add a Custom Empty State')).not.toBeInTheDocument();
  });

  it('shows neither help text nor a default message preview', async () => {
    renderSUT();

    await screen.findByLabelText('Empty state markdown');

    expect(screen.queryByText(/no data found/i)).not.toBeInTheDocument();
  });

  it('collapses and clears the text when the section is removed', async () => {
    renderSUT();
    await userEvent.click(await screen.findByTitle('Remove Custom Empty State'));

    await screen.findByTitle('Add a Custom Empty State');

    expect(screen.queryByLabelText('Empty state markdown')).not.toBeInTheDocument();
  });

  it('activates the preview while the editor is open', async () => {
    const setActive = jest.fn();

    render(
      <EmptyStatePreviewContext.Provider value={{ active: false, setActive }}>{tree(widget, jest.fn())}</EmptyStatePreviewContext.Provider>,
    );

    await screen.findByLabelText('Empty state markdown');

    expect(setActive).toHaveBeenLastCalledWith(true);
  });

  it('does not activate the preview while the section is collapsed', async () => {
    const setActive = jest.fn();

    render(
      <EmptyStatePreviewContext.Provider value={{ active: false, setActive }}>{tree(noTextWidget, jest.fn())}</EmptyStatePreviewContext.Provider>,
    );

    await screen.findByTitle('Add a Custom Empty State');

    expect(setActive).toHaveBeenLastCalledWith(false);
  });

  it('shows the number of characters', async () => {
    renderSUT();

    await screen.findByText(`14 / ${EMPTY_STATE_MAX_LENGTH}`);
  });

  describe('while typing', () => {
    /* eslint-disable testing-library/prefer-user-event */
    const editor = () => screen.getByLabelText('Empty state markdown');
    const type = (text: string) => fireEvent.change(editor(), { target: { value: text } });
    const finishDebounce = () =>
      act(() => {
        jest.advanceTimersByTime(200);
      });
    const updateButton = () => screen.getByRole('button', { name: /update widget/i });
    // Waits until the asynchronous submit has finished (the button reads "Updating widget..." meanwhile).
    const submit = async () => {
      fireEvent.click(updateButton());
      await screen.findByRole('button', { name: /update widget/i });
    };

    beforeEach(() => {
      jest.useFakeTimers();
    });

    afterEach(() => {
      jest.useRealTimers();
    });

    it('dispatches the final text once after the debounce', () => {
      renderSUT();

      type('New');
      type('New text');

      expect(updateEmptyState).not.toHaveBeenCalled();

      finishDebounce();

      expect(updateEmptyState).toHaveBeenCalledTimes(1);
      expect(updateEmptyState).toHaveBeenCalledWith(widget, 'New text');
      expect(dispatch).toHaveBeenCalledTimes(1);
    });

    it('keeps whitespace-only text in the editor when the stored empty state is cleared', () => {
      const { rerender } = renderSUT();

      type('   ');
      finishDebounce();

      expect(updateEmptyState).toHaveBeenCalledWith(widget, '   ');

      // The store normalizes whitespace-only text to `undefined`.
      rerender(tree(widget.withEmptyState(undefined), jest.fn(() => Promise.resolve())));

      expect(editor()).toHaveValue('   ');
    });

    it('takes over the stored text when a different widget is edited', () => {
      const { rerender } = renderSUT();

      type('Unsaved');

      const otherWidget = Widget.builder().id('w2').type('dummy').config({}).build().withEmptyState('Other text');
      rerender(tree(otherWidget, jest.fn(() => Promise.resolve())));

      expect(editor()).toHaveValue('Other text');
    });

    it('does not dispatch a pending change after the editor is closed', () => {
      const { unmount } = renderSUT();

      type('Discarded text');
      unmount();
      finishDebounce();

      expect(updateEmptyState).not.toHaveBeenCalled();
      expect(dispatch).not.toHaveBeenCalled();
    });

    it('applies a pending change when the widget is submitted before the debounce', async () => {
      const onSubmit = jest.fn((_newWidget: Widget, _hasChanges: boolean) => Promise.resolve());
      renderSUT(widget, onSubmit);

      type('Quick text');
      await submit();

      expect(onSubmit).toHaveBeenCalledTimes(1);

      const [submittedWidget, hasChanges] = onSubmit.mock.calls[0];

      expect(submittedWidget.emptyState).toBe('Quick text');
      expect(hasChanges).toBe(true);

      finishDebounce();

      expect(updateEmptyState).not.toHaveBeenCalled();
    });

    it('does not report changes on submit when the change was already dispatched', async () => {
      const onSubmit = jest.fn((_newWidget: Widget, _hasChanges: boolean) => Promise.resolve());
      renderSUT(widget, onSubmit);

      type('Dispatched text');
      finishDebounce();
      await submit();

      expect(onSubmit).toHaveBeenCalledWith(widget, false);
    });

    it('shows an error and disables submission while the text is too long', () => {
      renderSUT();

      type('a'.repeat(EMPTY_STATE_MAX_LENGTH));

      expect(screen.getByText(`${EMPTY_STATE_MAX_LENGTH} / ${EMPTY_STATE_MAX_LENGTH}`)).toBeInTheDocument();
      expect(screen.queryByRole('alert')).not.toBeInTheDocument();
      expect(updateButton()).toBeEnabled();

      type('a'.repeat(EMPTY_STATE_MAX_LENGTH + 1));

      expect(screen.getByText(`${EMPTY_STATE_MAX_LENGTH + 1} / ${EMPTY_STATE_MAX_LENGTH}`)).toBeInTheDocument();
      expect(screen.getByRole('alert')).toHaveTextContent(/must not be longer than 4000 characters/i);
      expect(updateButton()).toBeDisabled();

      type('Short again');

      expect(screen.queryByRole('alert')).not.toBeInTheDocument();
      expect(updateButton()).toBeEnabled();
    });

    it('does not dispatch text which is too long', () => {
      renderSUT();

      type('a'.repeat(EMPTY_STATE_MAX_LENGTH + 1));
      finishDebounce();

      expect(updateEmptyState).not.toHaveBeenCalled();
    });
    /* eslint-enable testing-library/prefer-user-event */
  });
});
