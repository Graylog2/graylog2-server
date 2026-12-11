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
import type { SyntheticEvent } from 'react';

import type { StepsType } from 'components/common/Wizard';
import type { EntitySharePayload } from 'actions/permissions/EntityShareActions';
import type { ParameterJson } from 'views/logic/parameters/Parameter';
import { SYSTEM_EVENT_DEFINITION_TYPE } from 'components/event-definitions/constants';

type Provider = {
  type: string;
  template: string;
  require_values: boolean;
  exclude_empty_fields: boolean;
  table_name: string;
  key_field: string;
};

type FieldSpec = {
  [key: string]: {
    data_type: 'string' | 'error';
    providers: Array<Provider>;
  };
};

type Notification = {
  type: string;
  notification_id: string;
  notification_parameters: { type: string };
};

export type Scheduler = {
  data: {
    type: string;
    timerange_from: number;
    timerange_to: number;
    held_back?: string;
  };
  next_time: string;
  triggered_at: string;
  queued_notifications: number;
  is_scheduled: boolean;
  status: 'runnable' | 'running' | 'complete' | 'paused' | 'error' | 'cancelled';
};

export type SearchFilter = {
  id: string;
  type: 'referenced' | 'inlineQueryString';
  title: string;
  queryString: string;
  disabled: boolean;
  negation: boolean;
  frontendId?: string;
  description?: string;
};

export type EventDefinitionSeries = {
  id: string;
  type?: string;
  field?: string | null;
  percentile?: number;
  strategy?: string;
};

export type EventProcessorConfig = {
  type: string;
  query?: string;
  query_parameters?: ParameterJson[];
  filters?: SearchFilter[];
  streams?: string[];
  stream_categories?: string[];
  group_by?: string[];
  _is_scheduled?: boolean;
  series?: Array<EventDefinitionSeries>;
  conditions?: {
    expression: string | null | {};
  };
  search_within_ms?: number;
  execute_every_ms?: number;
  use_cron_scheduling?: boolean;
  cron_expression?: string;
  cron_timezone?: string;
  event_limit?: number;
};

export type EventDefinition = {
  _scope: string;
  _entity_source: any;
  id: string;
  title: string;
  description: string;
  priority: number;
  alert: boolean;
  state: 'ENABLED' | 'DISABLED';
  config: EventProcessorConfig;
  field_spec: FieldSpec;
  key_spec: string[];
  notification_settings: {
    grace_period_ms: number;
    backlog_size: number;
  };
  notifications: Array<Notification>;
  remediation_steps: string;
  event_procedure: string;
  storage: Array<{
    type: string;
    streams: number[] | string[];
  }>;
  tags: string[];
  updated_at: string | null;
  matched_at: string;
  scheduler: Scheduler;
  event_summary_template: string;
  tactics_techniques: string[];
  share_request?: EntitySharePayload;
};

export type EventDefinitionFormControlsProps = {
  action: 'edit' | 'create';
  activeStepIndex: number;
  onCancel: () => void;
  onOpenNextPage: () => void;
  onOpenPrevPage: () => void;
  onSubmit: (event: SyntheticEvent) => void;
  steps: StepsType<string>;
  isSubmitting?: boolean;
  disabledSubmit?: boolean;
};

export const isSystemEventDefinition = (eventDefinition: EventDefinition) =>
  eventDefinition?.config?.type === SYSTEM_EVENT_DEFINITION_TYPE;

export const isIlluminateEventDefinition = (eventDefinition: EventDefinition) =>
  eventDefinition?._scope === 'ILLUMINATE';

export const isAggregationEventDefinition = (eventDefinition: EventDefinition) =>
  eventDefinition?.config?.type === 'aggregation-v1';

export const isSigmaEventDefinition = (eventDefinition: EventDefinition) =>
  eventDefinition?.config?.type === 'sigma-v1';
