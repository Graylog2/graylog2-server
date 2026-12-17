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
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, renderHook } from 'wrappedTestingLibrary/hooks';

import { EventsDefinitions } from '@graylog/server-api';

import { asMock } from 'helpers/mocking';
import UserNotification from 'util/UserNotification';
import type { EventDefinition } from 'components/event-definitions/event-definitions-types';

import useEventDefinitionMutations from './useEventDefinitionMutations';

jest.mock('@graylog/server-api', () => ({
  EventsDefinitions: { create: jest.fn() },
}));

jest.mock('util/UserNotification', () => ({
  __esModule: true,
  default: { error: jest.fn(), success: jest.fn() },
}));

const eventDefinition = { id: 'definition-1', title: 'Failed logins', config: {} } as EventDefinition;

const renderMutations = (queryClient: QueryClient, options?: { showsValidationErrors?: boolean }) =>
  renderHook(() => useEventDefinitionMutations(options), {
    wrapper: ({ children }: { children: React.ReactNode }) =>
      React.createElement(QueryClientProvider, { client: queryClient }, children as React.ReactElement),
  });

describe('useEventDefinitionMutations', () => {
  let queryClient: QueryClient;

  beforeEach(() => {
    jest.clearAllMocks();
    queryClient = new QueryClient({ defaultOptions: { mutations: { retry: false } } });
  });

  describe('when creating fails', () => {
    const validationFailure = { status: 400, additional: { body: { failed: true, errors: { streams: ['Missing'] } } } };
    const serverError = { status: 500, additional: { body: { message: 'Boom' } } };

    const createFailing = async (error: unknown, options?: { showsValidationErrors?: boolean }) => {
      asMock(EventsDefinitions.create).mockRejectedValue(error);
      const { result } = renderMutations(queryClient, options);

      await act(() => expect(result.current.createEventDefinition(eventDefinition)).rejects.toBe(error));
    };

    it('shows an error toast by default', async () => {
      await createFailing(validationFailure);

      expect(UserNotification.error).toHaveBeenCalled();
    });

    it('skips the toast for validation failures the caller shows inline', async () => {
      await createFailing(validationFailure, { showsValidationErrors: true });

      expect(UserNotification.error).not.toHaveBeenCalled();
    });

    it('still shows a toast for other failures when the caller shows validation errors inline', async () => {
      await createFailing(serverError, { showsValidationErrors: true });

      expect(UserNotification.error).toHaveBeenCalled();
    });
  });
});
