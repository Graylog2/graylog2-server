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
import { fireEvent, render, screen } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import { asMock } from 'helpers/mocking';
import Widget from 'views/logic/widgets/Widget';
import WidgetContext from 'views/components/contexts/WidgetContext';
import useViewsDispatch from 'views/stores/useViewsDispatch';
import { updateEmptyState } from 'views/logic/slices/widgetActions';

import EmptyStateConfiguration from './EmptyStateConfiguration';

jest.mock('views/stores/useViewsDispatch');

// The real editor is backed by Ace, which does not expose its document through a textbox in jsdom.
// The real preview is kept so that markdown rendering is genuinely exercised.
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

  const renderSUT = (w: Widget = widget) =>
    render(
      <WidgetContext.Provider value={w}>
        <EmptyStateConfiguration />
      </WidgetContext.Provider>,
    );

  const expand = async () => userEvent.click(await screen.findByRole('button', { name: /empty state configuration/i }));

  beforeEach(() => {
    jest.clearAllMocks();
    asMock(useViewsDispatch).mockReturnValue(dispatch);
  });

  it('shows the heading and is collapsed by default', async () => {
    renderSUT();

    await screen.findByText('Empty State Configuration');

    expect(screen.queryByLabelText('Empty state markdown')).not.toBeInTheDocument();
  });

  it('shows the current text in the editor', async () => {
    renderSUT();
    await expand();

    expect(await screen.findByLabelText('Empty state markdown')).toHaveValue('Nothing *here*');
  });

  it('shows the default message as help text', async () => {
    renderSUT();
    await expand();

    const help = await screen.findByTestId('default-empty-state');

    expect(help).toHaveTextContent('No data found');
    expect(help).toHaveTextContent('This widget returned no results for the query and selected time range.');
  });

  it('dispatches updateEmptyState when typing', async () => {
    renderSUT();
    await expand();

    // eslint-disable-next-line testing-library/prefer-user-event
    fireEvent.change(await screen.findByLabelText('Empty state markdown'), { target: { value: 'New text' } });

    expect(updateEmptyState).toHaveBeenLastCalledWith(widget, 'New text');
    expect(dispatch).toHaveBeenCalled();
  });

  it('renders the default message as markdown preview', async () => {
    renderSUT();
    await expand();

    const bold = await screen.findByText('No data found');

    expect(bold.tagName).toBe('STRONG');
  });
});
