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
import { render, screen, waitFor } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';
import { applyTimeoutMultiplier } from 'jest-preset-graylog/lib/timeouts';

import mockSearchesClusterConfig from 'fixtures/searchClusterConfig';
import type { WidgetEditingState, WidgetFocusingState } from 'views/components/contexts/WidgetFocusContext';
import WidgetFocusContext from 'views/components/contexts/WidgetFocusContext';
import TestStoreProvider from 'views/test/TestStoreProvider';
import useViewsPlugin from 'views/test/testViewsPlugin';
import { setGlobalOverride } from 'views/logic/slices/searchExecutionSlice';
import { executeActiveQuery } from 'views/logic/slices/viewSlice';
import suppressConsole from 'helpers/suppressConsole';
import { createViewWithWidgets } from 'fixtures/searches';
import MessagesWidget from 'views/logic/widgets/MessagesWidget';
import validateQuery from 'views/components/searchbar/queryvalidation/validateQuery';

import OriginalDashboardSearchBar from './DashboardSearchBar';

jest.mock('hooks/useHotkey', () => jest.fn());
jest.mock('views/components/searchbar/queryinput/QueryInput');
jest.mock('views/components/DashboardActionsMenu', () => () => <span>View Actions</span>);
jest.mock('views/logic/fieldtypes/useFieldTypes');
jest.mock('views/hooks/useAutoRefresh');

jest.mock('views/hooks/useMinimumRefreshInterval', () => () => ({
  data: 'PT1S',
  isInitialLoading: false,
}));

jest.mock('hooks/useSearchConfiguration', () => () => ({
  config: mockSearchesClusterConfig,
  refresh: () => {},
}));

jest.mock('views/components/searchbar/queryvalidation/validateQuery', () =>
  jest.fn(() =>
    Promise.resolve({
      status: 'OK',
      explanations: [],
    }),
  ),
);

jest.mock('views/logic/slices/searchExecutionSlice', () => ({
  ...jest.requireActual('views/logic/slices/searchExecutionSlice'),
  setGlobalOverride: jest.fn(() => async () => {}),
}));

jest.mock('views/logic/slices/viewSlice', () => ({
  ...jest.requireActual('views/logic/slices/viewSlice'),
  executeActiveQuery: jest.fn(() => async () => {}),
}));

const DashboardSearchBar = ({
  view = undefined,
}: {
  view?: React.ComponentProps<typeof TestStoreProvider>['view'];
}) => (
  <TestStoreProvider view={view}>
    <OriginalDashboardSearchBar scrollContainer={{ current: null }} />
  </TestStoreProvider>
);

describe('DashboardSearchBar', () => {
  afterEach(() => {
    jest.clearAllMocks();
  });

  useViewsPlugin();

  it('should render the DashboardSearchBar', async () => {
    render(<DashboardSearchBar />);

    await screen.findByLabelText('Open Time Range Selector');
    await screen.findByLabelText('Search Time Range, Opens Time Range Selector On Click');
    await screen.findByLabelText('Refresh Search Controls');
    await screen.findByRole('button', { name: /perform search/i });
  });

  it('defaults to no override being selected', async () => {
    render(<DashboardSearchBar />);

    await screen.findByText('No Override');
  });

  it('should trigger search execution on submit when there are no changes', async () => {
    render(<DashboardSearchBar />);

    const searchButton = await screen.findByRole('button', { name: /perform search/i });

    await waitFor(() => expect(searchButton).not.toHaveAttribute('data-disabled'));

    await userEvent.click(searchButton);

    await waitFor(() => expect(executeActiveQuery).toHaveBeenCalledTimes(1));
  });

  it(
    'should trigger search execution and set global override on submit when there are changes',
    async () => {
      render(<DashboardSearchBar />);

      const timeRangeFilter = await screen.findByText(/no override/i);

      // TODO: Fix nested `form`-elements and remove `suppressConsole` here.
      await suppressConsole(() => userEvent.click(timeRangeFilter));

      await userEvent.click(await screen.findByRole('tab', { name: 'Relative' }));
      const timeRangePickerSubmitButton = await screen.findByRole('button', { name: 'Update time range' });
      await waitFor(() => expect(timeRangePickerSubmitButton).toBeEnabled());
      await userEvent.click(timeRangePickerSubmitButton);

      const searchButton = await screen.findByRole('button', {
        name: /perform search \(changes were made after last search execution\)/i,
      });

      await waitFor(() => expect(searchButton).not.toHaveAttribute('data-disabled'));

      await userEvent.click(searchButton);

      await waitFor(() => expect(setGlobalOverride).toHaveBeenCalledWith('', { type: 'relative', from: 300 }));
      await waitFor(() => expect(executeActiveQuery).toHaveBeenCalledTimes(1));
    },
    applyTimeoutMultiplier(10000),
  );

  it('validates against the time range of all widgets when there is no override', async () => {
    const view = createViewWithWidgets(
      [
        MessagesWidget.builder().id('widget-1').timerange({ type: 'relative', range: 300 }).build(),
        MessagesWidget.builder().id('widget-2').timerange({ type: 'relative', range: 86400 }).build(),
      ],
      {},
    );

    render(<DashboardSearchBar view={view} />);

    await waitFor(() =>
      expect(validateQuery).toHaveBeenCalledWith(
        expect.objectContaining({ timeRange: { type: 'relative', range: 86400 } }),
        expect.anything(),
      ),
    );
  });

  it('should hide the save and load controls if a widget is being edited', async () => {
    const focusedWidget: WidgetEditingState = { id: 'foo', editing: true, focusing: true };
    const widgetFocusContext = {
      focusedWidget,
      setWidgetFocusing: () => {},
      setWidgetEditing: () => {},
      unsetWidgetFocusing: () => {},
      unsetWidgetEditing: () => {},
    };

    render(
      <WidgetFocusContext.Provider value={widgetFocusContext}>
        <DashboardSearchBar />
      </WidgetFocusContext.Provider>,
    );

    await screen.findByText('Not updating');

    const saveBtn = screen.queryByText('View Actions');

    expect(saveBtn).toBeNull();
  });

  it('should show the save and load controls if a widget is not being edited', async () => {
    const focusedWidget: WidgetFocusingState = { id: 'foo', editing: false, focusing: true };
    const widgetFocusContext = {
      focusedWidget,
      setWidgetFocusing: () => {},
      setWidgetEditing: () => {},
      unsetWidgetFocusing: () => {},
      unsetWidgetEditing: () => {},
    };

    render(
      <WidgetFocusContext.Provider value={widgetFocusContext}>
        <DashboardSearchBar />
      </WidgetFocusContext.Provider>,
    );

    await screen.findByText('View Actions');
  });
});
