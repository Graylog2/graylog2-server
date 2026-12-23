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
import { useMutation, useQueryClient } from '@tanstack/react-query';
import pick from 'lodash/pick';
import cloneDeep from 'lodash/cloneDeep';
import omit from 'lodash/omit';

import { EventsDefinitions } from '@graylog/server-api';

import UserNotification from 'util/UserNotification';
import type { EntityShare } from 'actions/permissions/EntityShareActions';

import {
  EVENT_DEFINITIONS_QUERY_KEY,
  deleteEventDefinition,
  enableEventDefinition,
  isValidationFailure,
} from './useEventDefinitions';

import type { EventDefinition } from '../event-definitions-types';

const extractSchedulerInfo = (eventDefinition: EventDefinition) => {
  // Removes the internal "_is_scheduled" field from the event definition data. We only use this to pass-through
  // the flag from the form.
  const clonedEventDefinition = cloneDeep(eventDefinition);
  const { _is_scheduled } = pick(clonedEventDefinition.config, ['_is_scheduled']);

  clonedEventDefinition.config = omit(clonedEventDefinition.config, ['_is_scheduled']);

  return { eventDefinition: clonedEventDefinition, isScheduled: _is_scheduled ?? true };
};

const createEventDefinition = async (newEventDefinition: EventDefinition & EntityShare) => {
  const { share_request, ...rest } = newEventDefinition;
  const { eventDefinition, isScheduled } = extractSchedulerInfo(rest);

  return EventsDefinitions.create(isScheduled, {
    entity: { ...eventDefinition, tactics_techniques: eventDefinition.tactics_techniques ?? [] },
    share_request: {
      selected_collections: share_request?.selected_collections,
      selected_grantee_capabilities: share_request?.selected_grantee_capabilities?.toJS(),
    },
  }) as Promise<EventDefinition>;
};

type Options = {
  // Set when the caller shows validation failures inline, so they don't also show up as a toast.
  showsValidationErrors?: boolean;
};

const useEventDefinitionMutations = ({ showsValidationErrors = false }: Options = {}) => {
  const queryClient = useQueryClient();
  const invalidateEventDefinitions = () => {
    queryClient.invalidateQueries({ queryKey: EVENT_DEFINITIONS_QUERY_KEY });
  };

  const createMutation = useMutation({
    mutationFn: createEventDefinition,
    onError: (errorThrown) => {
      if (showsValidationErrors && isValidationFailure(errorThrown)) {
        return;
      }

      UserNotification.error(
        `Saving EventDefinition failed with status: ${errorThrown}`,
        'Could not save EventDefinition',
      );
    },
    onSuccess: (eventDefinition: EventDefinition) => {
      UserNotification.success(
        'Event Definition created successfully',
        `Event Definition "${eventDefinition.title}" was created successfully.`,
      );
      invalidateEventDefinitions();
    },
  });
  const enableMutation = useMutation({ mutationFn: enableEventDefinition, onSuccess: invalidateEventDefinitions });
  const deleteMutation = useMutation({ mutationFn: deleteEventDefinition, onSuccess: invalidateEventDefinitions });

  return {
    createEventDefinition: createMutation.mutateAsync,
    enableEventDefinition: enableMutation.mutateAsync,
    deleteEventDefinition: deleteMutation.mutateAsync,
  };
};

export default useEventDefinitionMutations;
