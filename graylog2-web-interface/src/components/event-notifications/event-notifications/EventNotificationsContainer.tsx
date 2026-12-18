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
import { useMemo, useCallback } from 'react';
import { useQueryClient } from '@tanstack/react-query';

import type { ColumnRenderers } from 'components/common/EntityDataTable';
import { QueryHelper, PaginatedEntityTable } from 'components/common';
import type { EventNotification, TestResults } from 'components/event-notifications/hooks/useEventNotifications';
import useSendTelemetry from 'logic/telemetry/useSendTelemetry';
import { TELEMETRY_EVENT_TYPE } from 'logic/telemetry/Constants';
import type { ColumnRenderersByAttribute } from 'components/common/EntityDataTable/types';
import usePluggableEntityTableElements from 'hooks/usePluggableEntityTableElements';
import type { SearchParams } from 'stores/PaginationTypes';
import CurrentUser from 'logic/users/CurrentUser';
import type { PaginatedResponse } from 'components/common/PaginatedEntityTable/useFetchEntities';
import { COLUMN_WIDTH } from 'components/common/EntityDataTable/Constants';
import SharedWithOthersCell from 'components/permissions/SharedWithOthers/SharedWithOthersCell';
import { SHARED_WITH_OTHERS_ID } from 'components/permissions/SharedWithOthers/Constants';
import useSharedWithOthersSection from 'components/permissions/SharedWithOthers/useSharedWithOthersSection';
import { createGRN } from 'logic/permissions/GRN';

import NotificationConfigTypeCell from './NotificationConfigTypeCell';
import NotificationTitle from './NotificationTitle';
import EventNotificationActions from './EventNotificationActions';
import BulkActions from './BulkActions';
import getEventNotificationTableElements from './Constants';

import { keyFn, fetchEventNotifications } from '../hooks/useEventNotifications';
import useNotificationTest from '../hooks/useNotificationTest';

const customColumnRenderers = (
  testResults: TestResults,
  pluggableColumnRenderers?: ColumnRenderersByAttribute<EventNotification>,
): ColumnRenderers<EventNotification> => ({
  attributes: {
    title: {
      renderCell: (_title: string, notification) => (
        <NotificationTitle notification={notification} testResults={testResults} />
      ),
    },
    type: {
      renderCell: (_type: string, notification) => <NotificationConfigTypeCell notification={notification} />,
      staticWidth: 230,
    },
    [SHARED_WITH_OTHERS_ID]: {
      renderCell: (_value: unknown, notification) => (
        <SharedWithOthersCell entityId={notification.id} grn={createGRN('notification', notification.id)} />
      ),
      staticWidth: COLUMN_WIDTH.tags,
    },
    ...(pluggableColumnRenderers || {}),
  },
});

const EventNotificationsContainer = () => {
  const { isLoadingTest, testResults, getNotificationTest } = useNotificationTest();
  const sendTelemetry = useSendTelemetry('event-notification');
  const { pluggableColumnRenderers, pluggableAttributes, pluggableExpandedSections } =
    usePluggableEntityTableElements<EventNotification>(null, 'notification');
  const sharedWithOthersSection = useSharedWithOthersSection<EventNotification>('notification', 'notification');

  const { defaultLayout, additionalAttributes } = getEventNotificationTableElements(pluggableAttributes);
  const columnRenderers = useMemo(
    () => customColumnRenderers(testResults, pluggableColumnRenderers),
    [testResults, pluggableColumnRenderers],
  );
  const queryClient = useQueryClient();

  const handleTest = useCallback(
    (notification: EventNotification) => {
      sendTelemetry(TELEMETRY_EVENT_TYPE.NOTIFICATIONS.ROW_ACTION_TEST_CLICKED, {
        app_action_value: 'notification-test',
      });

      getNotificationTest(notification);
      queryClient.invalidateQueries({ queryKey: keyFn() });
    },
    [getNotificationTest, queryClient, sendTelemetry],
  );
  const renderEvenNotificationActions = useCallback(
    (listItem: EventNotification) => (
      <EventNotificationActions notification={listItem} isTestLoading={isLoadingTest} onTest={handleTest} />
    ),
    [handleTest, isLoadingTest],
  );

  const fetchEntities = async (searchParams: SearchParams): Promise<PaginatedResponse<EventNotification>> => {
    CurrentUser.reload();

    return fetchEventNotifications(searchParams);
  };

  return (
    <PaginatedEntityTable<EventNotification>
      humanName="event notifications"
      queryHelpComponent={<QueryHelper entityName="notification" />}
      entityActions={renderEvenNotificationActions}
      tableLayout={defaultLayout}
      fetchEntities={fetchEntities}
      additionalAttributes={additionalAttributes}
      expandedSectionRenderers={{ ...pluggableExpandedSections, ...sharedWithOthersSection }}
      keyFn={keyFn}
      bulkSelection={{ actions: <BulkActions /> }}
      entityAttributesAreCamelCase
      columnRenderers={columnRenderers}
    />
  );
};

export default EventNotificationsContainer;
