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
import React from 'react';
import { renderHook, waitFor } from 'wrappedTestingLibrary/hooks';
import { QueryClientProvider, QueryClient } from '@tanstack/react-query';

import { EventsDefinitions } from '@graylog/server-api';

import {
  mockEventDefinitionTwoAggregations,
  mockedMappedAggregation,
} from 'helpers/mocking/EventAndEventDefinitions_mock';
import suppressConsole from 'helpers/suppressConsole';
import UserNotification from 'util/UserNotification';
import asMock from 'helpers/mocking/AsMock';
import fetch from 'logic/rest/FetchProvider';
import FetchError from 'logic/errors/FetchError';
import useEventDefinition, { definitionsUrl } from 'hooks/useEventDefinition';

const definitionUrl = definitionsUrl(mockEventDefinitionTwoAggregations.id);

jest.mock('logic/rest/FetchProvider', () => jest.fn(() => Promise.resolve()));

jest.mock('@graylog/server-api', () => ({
  EventsDefinitions: { get: jest.fn() },
}));

jest.mock('util/UserNotification', () => ({
  error: jest.fn(),
  success: jest.fn(),
}));

jest.mock('views/logic/Widgets', () => ({
  ...jest.requireActual('views/logic/Widgets'),
  widgetDefinition: () => ({
    searchTypes: () => [
      {
        type: 'AGGREGATION',
        typeDefinition: {},
      },
    ],
  }),
}));

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: false,
    },
  },
});
const wrapper = ({ children }) => <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>;

describe('useEventDefinition', () => {
  afterEach(() => {
    jest.clearAllMocks();
  });

  it('should run fetch and store mapped response', async () => {
    asMock(fetch).mockImplementation(() => Promise.resolve(mockEventDefinitionTwoAggregations));
    const { result } = renderHook(() => useEventDefinition(mockEventDefinitionTwoAggregations.id), {
      wrapper,
    });

    await waitFor(() => expect(result.current.isFetched).toBeTruthy());

    expect(fetch).toHaveBeenCalledWith('GET', definitionUrl);

    expect(result.current.data.eventDefinition).toEqual(mockEventDefinitionTwoAggregations);

    expect(result.current.data.aggregations).toEqual(mockedMappedAggregation);
  });

  it('should keep the percentile in the series function', async () => {
    const eventDefinition = {
      ...mockEventDefinitionTwoAggregations,
      id: 'percentile-definition',
      config: {
        ...mockEventDefinitionTwoAggregations.config,
        series: [
          { id: 'count-field1', type: 'percentile', field: 'field1', percentile: 95 },
          { id: 'count-field2', type: 'count', field: 'field2' },
        ],
      },
    };
    asMock(fetch).mockImplementation(() => Promise.resolve(eventDefinition));
    const { result } = renderHook(() => useEventDefinition(eventDefinition.id), { wrapper });

    await waitFor(() => expect(result.current.isFetched).toBeTruthy());

    expect(result.current.data.aggregations[0].fnSeries).toBe('percentile(field1,95)');
  });

  it('should display notification on fail', async () => {
    await suppressConsole(async () => {
      asMock(fetch).mockImplementation(() => Promise.reject(new Error('Error')));

      renderHook(() => useEventDefinition(mockEventDefinitionTwoAggregations.id), { wrapper });

      await waitFor(() =>
        expect(UserNotification.error).toHaveBeenCalledWith(
          'Loading event definition failed with status: Error: Error',
          'Could not load event definition',
        ),
      );
    });
  });

  it('ignores a 403 quietly when asked to', async () => {
    asMock(EventsDefinitions.get).mockRejectedValue(new FetchError('Forbidden', 403, undefined));

    const { result } = renderHook(
      () => useEventDefinition(mockEventDefinitionTwoAggregations.id, { ignoreForbidden: true }),
      { wrapper },
    );

    await waitFor(() => expect(result.current.isFetched).toBeTruthy());

    expect(EventsDefinitions.get).toHaveBeenCalledWith(mockEventDefinitionTwoAggregations.id, {
      ignoreUnauthorized: true,
    });
    expect(fetch).not.toHaveBeenCalled();
    expect(UserNotification.error).not.toHaveBeenCalled();
    expect(result.current.data.eventDefinition).toBeNull();
  });
});
