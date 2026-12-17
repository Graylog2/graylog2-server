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
import * as Immutable from 'immutable';
import { render, screen, waitFor } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';
import { applyTimeoutMultiplier } from 'jest-preset-graylog/lib/timeouts';

import mockSearchesClusterConfig from 'fixtures/searchClusterConfig';
import type { WidgetEditingState, WidgetFocusingState } from 'views/components/contexts/WidgetFocusContext';
import WidgetFocusContext from 'views/components/contexts/WidgetFocusContext';
import TestStoreProvider from 'views/test/TestStoreProvider';
import useViewsPlugin from 'views/test/testViewsPlugin';
import { setGlobalOverride } from 'views/logic/slices/searchExecutionSlice';
import { executeActiveQuery, setActiveQuery } from 'views/logic/slices/viewSlice';
import suppressConsole from 'helpers/suppressConsole';
import { createSearch } from 'fixtures/searches';
import MessagesWidget from 'views/logic/widgets/MessagesWidget';
import TextWidget from 'views/logic/widgets/TextWidget';
import type Widget from 'views/logic/widgets/Widget';
import Query from 'views/logic/queries/Query';
import type { TimeRange } from 'views/logic/queries/Query';
import ViewState from 'views/logic/views/ViewState';
import validateQuery from 'views/components/searchbar/queryvalidation/validateQuery';
import useFieldTypes from 'views/logic/fieldtypes/useFieldTypes';
import useViewsDispatch from 'views/stores/useViewsDispatch';

import OriginalDashboardSearchBar from './DashboardSearchBar';

jest.mock('hooks/useHotkey', () => jest.fn());
jest.mock('views/components/searchbar/queryinput/QueryInput');
jest.mock('views/components/DashboardActionsMenu', () => () => <span>View Actions</span>);
jest.mock('views/logic/fieldtypes/useFieldTypes', () => jest.fn(() => ({ data: [] })));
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
  children = undefined,
}: React.PropsWithChildren<{
  view?: React.ComponentProps<typeof TestStoreProvider>['view'];
}>) => (
  <TestStoreProvider view={view}>
    <OriginalDashboardSearchBar scrollContainer={{ current: null }} />
    {children}
  </TestStoreProvider>
);

const createDashboard = (pages: Array<{ timerange?: TimeRange; widgets: Array<Widget> }>) => {
  const view = createSearch();
  const queryId = (index: number) => `query-id-${index + 1}`;
  const queries = pages.map(({ timerange }, index) => {
    const query = Query.builder().id(queryId(index));

    return (timerange ? query.timerange(timerange) : query).build();
  });
  const state = Object.fromEntries(
    pages.map(({ widgets }, index) => [queryId(index), ViewState.builder().widgets(widgets).build()]),
  );

  return view.toBuilder().search(view.search.toBuilder().queries(queries).build()).state(Immutable.Map(state)).build();
};

const SelectPage = ({ queryId }: { queryId: string }) => {
  const dispatch = useViewsDispatch();

  return (
    <button type="button" onClick={() => dispatch(setActiveQuery(queryId))}>
      Select page
    </button>
  );
};

const expectValidationWithTimeRange = (timeRange: TimeRange) =>
  waitFor(() => expect(validateQuery).toHaveBeenCalledWith(expect.objectContaining({ timeRange }), expect.anything()));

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

  it('validates and suggests fields for the time range of all widgets when there is no override', async () => {
    const view = createDashboard([
      {
        widgets: [
          MessagesWidget.builder().id('widget-1').timerange({ type: 'relative', range: 86400 }).build(),
          MessagesWidget.builder().id('widget-2').timerange({ type: 'relative', range: 300 }).build(),
        ],
      },
    ]);

    render(<DashboardSearchBar view={view} />);

    await expectValidationWithTimeRange({ type: 'relative', range: 86400 });
    expect(useFieldTypes).toHaveBeenCalledWith(undefined, { type: 'relative', range: 86400 });
  });

  it('uses the page time range for widgets without their own time range', async () => {
    const view = createDashboard([
      {
        timerange: { type: 'relative', range: 172800 },
        widgets: [
          MessagesWidget.builder().id('widget-1').timerange({ type: 'relative', range: 300 }).build(),
          TextWidget.builder().id('widget-2').build(),
        ],
      },
    ]);

    render(<DashboardSearchBar view={view} />);

    await expectValidationWithTimeRange({ type: 'relative', range: 172800 });
  });

  it('validates again when switching to a page with different widget time ranges', async () => {
    const view = createDashboard([
      { widgets: [MessagesWidget.builder().id('widget-1').timerange({ type: 'relative', range: 300 }).build()] },
      { widgets: [MessagesWidget.builder().id('widget-2').timerange({ type: 'relative', range: 86400 }).build()] },
    ]);

    render(
      <DashboardSearchBar view={view}>
        <SelectPage queryId="query-id-2" />
      </DashboardSearchBar>,
    );

    await expectValidationWithTimeRange({ type: 'relative', range: 300 });

    await userEvent.click(await screen.findByRole('button', { name: 'Select page' }));

    await expectValidationWithTimeRange({ type: 'relative', range: 86400 });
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
