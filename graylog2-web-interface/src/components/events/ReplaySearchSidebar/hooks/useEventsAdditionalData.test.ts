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
import useCanReadEventDefinition from 'components/event-definitions/hooks/useCanReadEventDefinition';
import type { Event } from 'components/events/events/types';
import type { EventDefinition } from 'components/event-definitions/event-definitions-types';

import useEventsAdditionalData from './useEventsAdditionalData';

jest.mock('hooks/useEventDefinition');
jest.mock('components/event-definitions/hooks/useCanReadEventDefinition');

const eventData = { id: 'event-id', event_definition_id: 'definition-id' } as Event;
const eventDefinition = { id: 'definition-id', title: 'Brute force' } as EventDefinition;

const loaded = (definition: EventDefinition | null, isFetched = true) =>
  asMock(useEventDefinition).mockReturnValue({
    data: { eventDefinition: definition, aggregations: [] },
    refetch: jest.fn(),
    isLoading: false,
    isFetched,
  });

describe('useEventsAdditionalData', () => {
  it("loads the event's event definition", () => {
    asMock(useCanReadEventDefinition).mockReturnValue(true);
    loaded(eventDefinition);

    const { result } = renderHook(() => useEventsAdditionalData({ eventData }));

    expect(useEventDefinition).toHaveBeenCalledWith('definition-id', { ignoreForbidden: false });
    expect(result.current.canReadEventDefinition).toBe(true);
  });

  // The loaded permissions miss grants made since the user logged in.
  it('loads the event definition quietly when the loaded permissions do not allow it', () => {
    asMock(useCanReadEventDefinition).mockReturnValue(false);
    loaded(eventDefinition);

    const { result } = renderHook(() => useEventsAdditionalData({ eventData }));

    expect(useEventDefinition).toHaveBeenCalledWith('definition-id', { ignoreForbidden: true });
    expect(result.current.canReadEventDefinition).toBe(true);
  });

  it('is loading until the event definition is fetched', () => {
    asMock(useCanReadEventDefinition).mockReturnValue(false);
    loaded(null, false);

    const { result } = renderHook(() => useEventsAdditionalData({ eventData }));

    expect(result.current.isLoadingEventDefinition).toBe(true);
    expect(result.current.meta).toBeNull();
  });

  it('is not loading without an event definition', () => {
    asMock(useCanReadEventDefinition).mockReturnValue(false);
    loaded(null, false);

    const { result } = renderHook(() => useEventsAdditionalData({ eventData: undefined }));

    expect(result.current.isLoadingEventDefinition).toBe(false);
  });

  it('hides an event definition the user may not read', () => {
    asMock(useCanReadEventDefinition).mockReturnValue(false);
    loaded(null);

    const { result } = renderHook(() => useEventsAdditionalData({ eventData }));

    expect(result.current.canReadEventDefinition).toBe(false);
  });
});
