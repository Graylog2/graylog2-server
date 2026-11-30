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
import { DEFAULT_EMPTY_STATE_MARKDOWN } from 'views/logic/widgets/emptyState';

import EmptyStateConfiguration from './EmptyStateConfiguration';

jest.mock('views/stores/useViewsDispatch');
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

    expect(screen.queryByRole('textbox')).not.toBeInTheDocument();
  });

  it('shows the current text in the editor', async () => {
    renderSUT();
    await expand();

    expect(await screen.findByRole('textbox')).toHaveValue('Nothing *here*');
  });

  it('shows the default message as help text', async () => {
    renderSUT();
    await expand();

    const help = await screen.findByTestId('default-empty-state');

    expect(help).toHaveTextContent('No data found');
    expect(help).toHaveTextContent('This widget returned no results for the query and selected time range.');
    expect(DEFAULT_EMPTY_STATE_MARKDOWN).toContain('No data found');
  });

  it('dispatches updateEmptyState when typing', async () => {
    renderSUT();
    await expand();

    // eslint-disable-next-line testing-library/prefer-user-event
    fireEvent.input(await screen.findByRole('textbox'), { target: { value: 'New text' } });

    expect(updateEmptyState).toHaveBeenLastCalledWith(widget, 'New text');
    expect(dispatch).toHaveBeenCalled();
  });

  it('renders a markdown preview of the text', async () => {
    renderSUT();
    await expand();

    await userEvent.click(await screen.findByText('Preview'));

    expect(await screen.findByText('here')).toBeInTheDocument();
  });
});
