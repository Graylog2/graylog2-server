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
import { useCallback, useState } from 'react';
import { useQueryClient } from '@tanstack/react-query';

import {
  enableEventDefinition,
  disableEventDefinition,
  EVENT_DEFINITIONS_QUERY_KEY,
} from 'components/event-definitions/hooks/useEventDefinitions';
import { Badge, BootstrapModalConfirm } from 'components/bootstrap';
import { Stack } from 'components/common';
import usePermissions from 'hooks/usePermissions';

import getHeldBackReason from './getHeldBackReason';

import type { EventDefinition } from '../event-definitions-types';
import { isSystemEventDefinition } from '../event-definitions-types';

const _title = (disabled: boolean, disabledChange: boolean, description: string) => {
  if (disabledChange) {
    return description;
  }

  return disabled ? 'Enable' : 'Disable';
};

type Props = {
  eventDefinition: EventDefinition;
};

const StatusCell = ({ eventDefinition }: Props) => {
  const [showConfirmDisableModal, setShowConfirmDisableModal] = useState<boolean>(false);
  const queryClient = useQueryClient();
  const isEnabled = eventDefinition?.state === 'ENABLED';
  const { isPermitted } = usePermissions();
  const disableChange =
    isSystemEventDefinition(eventDefinition) || !isPermitted(`eventdefinitions:edit:${eventDefinition.id}`);
  const description = isEnabled ? 'Enabled' : 'Disabled';
  const title = _title(!isEnabled, disableChange, description);
  const toggleIcon = isEnabled ? 'pause' : 'play_arrow';
  const heldBack = isEnabled ? getHeldBackReason(eventDefinition.scheduler) : undefined;

  const toggleEventDefinitionStatus = useCallback(async () => {
    if (isEnabled) {
      setShowConfirmDisableModal(true);
    } else {
      await enableEventDefinition(eventDefinition);
      await queryClient.invalidateQueries({ queryKey: EVENT_DEFINITIONS_QUERY_KEY });
    }
  }, [isEnabled, eventDefinition, queryClient]);

  const handleConfirmDisable = useCallback(async () => {
    await disableEventDefinition(eventDefinition);
    await queryClient.invalidateQueries({ queryKey: EVENT_DEFINITIONS_QUERY_KEY });
    setShowConfirmDisableModal(false);
  }, [eventDefinition, queryClient]);

  return (
    <>
      <Stack gap="xs" align="flex-start">
        <Badge
          color={isEnabled ? 'success' : 'warning'}
          variant="light"
          onClick={disableChange ? undefined : toggleEventDefinitionStatus}
          title={title}
          aria-label={title}
          rightIcon={disableChange ? undefined : toggleIcon}>
          {description}
        </Badge>
        {heldBack && (
          <Badge color="warning" variant="light" dot title={heldBack.description}>
            {heldBack.label}
          </Badge>
        )}
      </Stack>
      {showConfirmDisableModal && (
        <BootstrapModalConfirm
          showModal
          title="Disable event definition"
          onConfirm={handleConfirmDisable}
          onCancel={() => setShowConfirmDisableModal(false)}>
          {`Do you really want to disable event definition '${eventDefinition.title}'?`}
        </BootstrapModalConfirm>
      )}
    </>
  );
};

export default StatusCell;
