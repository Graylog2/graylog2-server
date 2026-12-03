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
import { renderHook } from 'wrappedTestingLibrary/hooks';

import { asMock } from 'helpers/mocking';
import useEventDefinition from 'hooks/useEventDefinition';
import usePermissions from 'hooks/usePermissions';
import type { Event } from 'components/events/events/types';

import useEventsAdditionalData from './useEventsAdditionalData';

jest.mock('hooks/useEventDefinition');
jest.mock('hooks/usePermissions');

const eventData = { id: 'event-id', event_definition_id: 'definition-id' } as Event;

const permitted = (isPermitted: boolean) =>
  asMock(usePermissions).mockReturnValue({
    isPermitted: () => isPermitted,
    isAnyPermitted: () => isPermitted,
    isAdmin: false,
  } as ReturnType<typeof usePermissions>);

describe('useEventsAdditionalData', () => {
  beforeEach(() => {
    asMock(useEventDefinition).mockReturnValue({
      data: { eventDefinition: null, aggregations: [] },
      refetch: jest.fn(),
      isLoading: false,
      isFetched: true,
    });
  });

  it("loads the event's event definition", () => {
    permitted(true);

    const { result } = renderHook(() => useEventsAdditionalData({ eventData }));

    expect(useEventDefinition).toHaveBeenCalledWith('definition-id');
    expect(result.current.canReadEventDefinition).toBe(true);
  });

  it('does not load an event definition the user may not read', () => {
    permitted(false);

    const { result } = renderHook(() => useEventsAdditionalData({ eventData }));

    expect(useEventDefinition).toHaveBeenCalledWith(undefined);
    expect(result.current.canReadEventDefinition).toBe(false);
  });
});
