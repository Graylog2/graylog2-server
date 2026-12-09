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
import React, { useMemo } from 'react';
import styled from 'styled-components';

import EventDetailsDefinitionList from 'components/events/events/EventDetailsDefinitionList';
import { eventTypeAttribute } from 'components/events/events/ColumnRenderers';
import type { EventReplaySideBarDetailsProps } from 'views/types';
import useEventsAdditionalData from 'components/events/ReplaySearchSidebar/hooks/useEventsAdditionalData';
import useEventById from 'hooks/useEventById';
import { Spinner } from 'components/common';
import { Alert } from 'components/bootstrap';
import ExpandableSection from 'components/events/ReplaySearchSidebar/ExpandableSection';
import EventDefinitionInfoList from 'components/event-definitions/replay-search/EventDefinitionInfoList';
import ReplaySearchContext from 'components/event-definitions/replay-search/ReplaySearchContext';
import type { ReplaySearchContextType } from 'components/event-definitions/replay-search/ReplaySearchContext';

const attributesList = [
  {
    id: 'timestamp',
    title: 'Timestamp',
    type: 'DATE',
  },
  {
    id: 'alert',
    title: 'Type',
  },
  {
    id: 'message',
    type: 'STRING',
    title: 'Message',
  },
];

const WordBreak = styled.span`
  word-break: break-all;
`;

const WordBreakRenderer = (val: string) => <WordBreak>{val}</WordBreak>;

const attributesRenderers = {
  alert: eventTypeAttribute,
  message: { renderCell: WordBreakRenderer },
};

const GeneralEventSideBar = ({ alertId, definitionId }: EventReplaySideBarDetailsProps) => {
  const { data: eventData, isLoading: isLoadingEvent } = useEventById(alertId);
  const resolvedDefinitionId = definitionId ?? eventData?.event_definition_id;
  const { meta, canReadEventDefinition, isLoadingEventDefinition } = useEventsAdditionalData({
    eventData,
    definitionId: resolvedDefinitionId,
  });

  const replaySearchContext = useMemo<ReplaySearchContextType>(
    () => ({
      alertId,
      definitionId: resolvedDefinitionId,
      type: eventData?.alert ? 'alert' : 'event',
    }),
    [alertId, resolvedDefinitionId, eventData?.alert],
  );

  if (alertId && isLoadingEvent) return <Spinner />;

  // useEventById notifies the user about the error.
  if (alertId && !eventData) {
    return <Alert bsStyle="danger">The event or alert could not be loaded.</Alert>;
  }

  if (!alertId && isLoadingEventDefinition) return <Spinner />;

  if (!alertId && !canReadEventDefinition) {
    return <Alert bsStyle="danger">The event definition could not be loaded.</Alert>;
  }

  return (
    <div>
      {alertId && (
        <ExpandableSection title="Event Details">
          <EventDetailsDefinitionList
            event={eventData}
            meta={meta}
            attributesList={attributesList}
            attributesRenderers={attributesRenderers}
          />
        </ExpandableSection>
      )}
      {isLoadingEventDefinition && <Spinner />}
      {canReadEventDefinition && (
        <ReplaySearchContext.Provider value={replaySearchContext}>
          <ExpandableSection title="Event Definition Details">
            <EventDefinitionInfoList />
          </ExpandableSection>
        </ReplaySearchContext.Provider>
      )}
    </div>
  );
};

export default GeneralEventSideBar;
