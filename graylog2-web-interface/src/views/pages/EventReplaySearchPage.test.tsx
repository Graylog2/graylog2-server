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
import { render, waitFor } from 'wrappedTestingLibrary';

import asMock from 'helpers/mocking/AsMock';
import SearchComponent from 'views/components/Search';
import StreamsContext from 'contexts/StreamsContext';
import UseCreateViewForEvent from 'views/logic/views/UseCreateViewForEvent';
import useProcessHooksForView from 'views/logic/views/UseProcessHooksForView';
import { createSearch } from 'fixtures/searches';
import useViewsPlugin from 'views/test/testViewsPlugin';
import SearchExecutionState from 'views/logic/search/SearchExecutionState';
import EventReplaySearchPage, { onErrorHandler } from 'views/pages/EventReplaySearchPage';
import useEventById from 'hooks/useEventById';
import useEventDefinition from 'hooks/useEventDefinition';
import useAlertAndEventDefinitionData from 'components/event-definitions/replay-search/hooks/useAlertAndEventDefinitionData';
import {
  mockedMappedAggregation,
  mockEventData,
  mockEventDefinitionTwoAggregations,
} from 'helpers/mocking/EventAndEventDefinitions_mock';
import useParams from 'routing/useParams';
import type { Stream } from 'logic/streams/types';
import RightSidebarProvider from 'contexts/RightSidebarProvider';
import ErrorsActions from 'actions/errors/ErrorsActions';
import FetchError from 'logic/errors/FetchError';
import type { EventNotification } from 'components/event-notifications/hooks/useEventNotifications';

jest.mock('logic/telemetry/useSendTelemetry', () => {
  const sendTelemetry = jest.fn();

  return () => sendTelemetry;
});

const mockView = createSearch();
jest.mock('util/AppConfig', () => jest.requireActual('util/AppConfig'));
jest.mock('views/components/Search');
jest.mock('routing/useParams');

jest.mock('views/logic/views/Actions');
jest.mock('views/logic/views/UseCreateViewForEvent');
jest.mock('views/logic/views/UseProcessHooksForView');
jest.mock('views/hooks/useCreateSearch');
jest.mock('hooks/useEventById');
jest.mock('hooks/useEventDefinition');
jest.mock('components/event-definitions/replay-search/hooks/useAlertAndEventDefinitionData');

jest.mock('actions/errors/ErrorsActions', () => ({
  report: jest.fn(),
}));

jest.mock('components/event-notifications/hooks/useEventNotifications', () => ({
  ...jest.requireActual('components/event-notifications/hooks/useEventNotifications'),
  useEventNotifications: jest.fn(() => ({ data: { notifications: [] as Array<EventNotification> }, isFetched: true })),
}));

jest.mock('views/logic/Widgets', () => ({
  ...jest.requireActual('views/logic/Widgets'),
  withWidgetDefinition: jest.requireActual('views/logic/WidgetTestHelpers').mockWithWidgetDefinition({
    searchTypes: () => [
      {
        type: 'AGGREGATION',
        typeDefinition: {},
      },
    ],
  }),
}));

describe('EventReplaySearchPage', () => {
  const SimpleReplaySearchPage = () => (
    <RightSidebarProvider>
      <StreamsContext.Provider value={[{ id: 'deadbeef', title: 'Teststream' } as Stream]}>
        <EventReplaySearchPage />
      </StreamsContext.Provider>
    </RightSidebarProvider>
  );

  useViewsPlugin();

  beforeEach(() => {
    asMock(useParams).mockReturnValue({ alertId: mockEventData.event.id });
    asMock(UseCreateViewForEvent).mockReturnValue(Promise.resolve(mockView));
    asMock(useProcessHooksForView).mockReturnValue({
      status: 'loaded',
      view: mockView,
      executionState: SearchExecutionState.empty(),
    });
    asMock(SearchComponent).mockImplementation(() => <span>Extended Search Page</span>);

    asMock(useEventById).mockImplementation(() => ({
      data: mockEventData.event,
      isLoading: false,
      isFetched: true,
      refetch: () => {},
    }));

    asMock(useEventDefinition).mockImplementation(() => ({
      data: { eventDefinition: mockEventDefinitionTwoAggregations, aggregations: mockedMappedAggregation },
      isLoading: false,
      isFetched: true,
      refetch: () => {},
    }));
  });

  it('should run useEventById, useEventDefinition, UseCreateViewForEvent with correct parameters', async () => {
    asMock(useAlertAndEventDefinitionData).mockImplementation(() => ({
      eventData: mockEventData.event,
      eventDefinition: mockEventDefinitionTwoAggregations,
      aggregations: mockedMappedAggregation,
      alertId: mockEventData.event.id,
      definitionId: mockEventDefinitionTwoAggregations.id,
      definitionTitle: mockEventDefinitionTwoAggregations.title,
      isLoading: false,
    }));

    render(<SimpleReplaySearchPage />);
    await waitFor(() => expect(useEventById).toHaveBeenCalledWith(mockEventData.event.id, { onErrorHandler }));
    await waitFor(() => expect(useEventDefinition).toHaveBeenCalledWith(mockEventData.event.event_definition_id));

    await expect(UseCreateViewForEvent).toHaveBeenCalledWith({
      eventData: mockEventData.event,
      eventDefinition: mockEventDefinitionTwoAggregations,
      aggregations: mockedMappedAggregation,
    });
  });

  describe('onErrorHandler', () => {
    afterEach(() => {
      asMock(ErrorsActions.report).mockClear();
    });

    it('reports a not found error when the event does not exist', () => {
      onErrorHandler(new FetchError('Not Found', 404, { message: "Event <missing-event-id> doesn't exist" }));

      expect(ErrorsActions.report).toHaveBeenCalledWith(expect.objectContaining({ type: 'NotFoundError' }));
    });

    it('does not report other errors', () => {
      onErrorHandler(new FetchError('Internal Server Error', 500, undefined));

      expect(ErrorsActions.report).not.toHaveBeenCalled();
    });
  });
});
