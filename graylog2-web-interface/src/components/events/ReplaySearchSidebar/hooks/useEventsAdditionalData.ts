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
import useEventDefinition from 'hooks/useEventDefinition';
import type { Event, EventsAdditionalData } from 'components/events/events/types';

const useEventsAdditionalData = ({ eventData, definitionId = null }: { eventData: Event; definitionId?: string }) => {
  const eventDefinitionId = definitionId ?? eventData?.event_definition_id;
  // Users may see events of event definitions they may not read, and their loaded permissions may be outdated.
  // Loading quietly also keeps the query key when the current user is reloaded.
  const { data, isFetched } = useEventDefinition(eventDefinitionId, { ignoreForbidden: true });
  // The query's initial data makes `isLoading` stay false.
  const isLoadingEventDefinition = !!eventDefinitionId && !isFetched;
  const eventDefinition = data?.eventDefinition;

  const meta: EventsAdditionalData = {
    context: { event_definitions: eventDefinition ? { [eventDefinitionId]: eventDefinition } : {} },
  };

  return {
    meta,
    canReadEventDefinition: !!eventDefinition,
    isLoadingEventDefinition,
    eventDefinitionEventProcedureId: eventDefinition?.event_procedure ?? '',
  };
};

export default useEventsAdditionalData;
