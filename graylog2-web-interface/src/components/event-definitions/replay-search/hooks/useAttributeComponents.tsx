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
import moment from 'moment/moment';
import styled, { css } from 'styled-components';

import { TIME_UNITS } from 'components/event-definitions/event-definition-types/FilterForm';
import { getPriorityName } from 'logic/alerts/EventDefinitionPriorityEnum';
import { extractDurationAndUnit } from 'components/common/TimeUnitInput';
import { Timestamp, HoverForHelp } from 'components/common';
import useReplaySearchContext from 'components/event-definitions/replay-search/hooks/useReplaySearchContext';
import SidebarNavigationLink from 'components/layout/RightSidebar/SidebarNavigationLink';
import SidebarEventDefinitionDetails from 'components/event-definitions/SidebarEventDefinitionDetails';
import Routes from 'routing/Routes';
import Link from 'components/common/Link';
import { describeExpression } from 'util/CronUtils';

import useAlertAndEventDefinitionData from './useAlertAndEventDefinitionData';

import Notifications from '../Notifications';

const AlertTimestamp = styled(Timestamp)(
  ({ theme }) => css`
    color: ${theme.colors.variant.darker.warning};
  `,
);

const EventDefinitionTitle = () => {
  const { alertId, definitionId } = useReplaySearchContext();
  const { eventDefinition } = useAlertAndEventDefinitionData(alertId, definitionId);

  return alertId ? (
    <SidebarNavigationLink content={SidebarEventDefinitionDetails(definitionId)}>
      {eventDefinition.title}
    </SidebarNavigationLink>
  ) : (
    <Link to={Routes.ALERTS.DEFINITIONS.show(definitionId)}>{eventDefinition.title}</Link>
  );
};

type AttributeComponent = {
  title: string;
  content: React.ReactNode;
  show?: boolean;
};

const useAttributeComponents = (): Array<AttributeComponent> => {
  const { alertId, definitionId, type } = useReplaySearchContext();
  const { eventData, eventDefinition } = useAlertAndEventDefinitionData(alertId, definitionId);

  return useMemo(() => {
    const isEventDefinition = type === 'event_definition';

    if (!eventDefinition) {
      return [{ title: 'Timestamp', content: <Timestamp dateTime={eventData?.timestamp} />, show: !isEventDefinition }];
    }

    const searchWithin = extractDurationAndUnit(eventDefinition.config.search_within_ms, TIME_UNITS);
    const executeEvery = extractDurationAndUnit(eventDefinition.config.execute_every_ms, TIME_UNITS);
    const {
      use_cron_scheduling: useCronScheduling,
      cron_expression: cronExpression,
      cron_timezone: cronTimezone,
    } = eventDefinition.config;
    const executeSearch = useCronScheduling
      ? {
          title: 'Execute search',
          content: `${describeExpression(cronExpression)} (${cronTimezone ?? 'UTC'})`,
        }
      : {
          title: 'Execute search every',
          content:
            executeEvery?.duration &&
            executeEvery?.unit &&
            `${executeEvery.duration} ${executeEvery.unit.toLowerCase()}`,
        };
    const isEDUpdatedAfterEvent =
      !isEventDefinition && moment(eventDefinition.updated_at).diff(eventData?.timestamp) > 0;

    const components: Array<AttributeComponent> = [
      {
        title: 'Event definition updated at',
        content: (
          <>
            <AlertTimestamp dateTime={eventDefinition.updated_at} />
            <HoverForHelp displayLeftMargin iconSize="xs">
              Event definition <i>{eventDefinition.title}</i> was edited after this event happened. Some of aggregations
              widgets might not be representative for this event.
            </HoverForHelp>
          </>
        ),
        show: isEDUpdatedAfterEvent,
      },
      {
        title: 'Event definition',
        content: <EventDefinitionTitle />,
        show: !isEventDefinition,
      },
      {
        title: 'Priority',
        content: getPriorityName(eventDefinition.priority),
      },
      executeSearch,
      {
        title: 'Search within',
        content:
          searchWithin?.duration && searchWithin?.unit && `${searchWithin.duration} ${searchWithin.unit.toLowerCase()}`,
      },
      {
        title: 'Notifications',
        content: <Notifications />,
      },
      { title: 'Description', content: eventDefinition.description },
    ];

    return components;
  }, [eventData?.timestamp, eventDefinition, type]);
};

export default useAttributeComponents;
