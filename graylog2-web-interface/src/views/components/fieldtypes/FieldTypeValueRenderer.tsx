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
import type { PluginExports } from 'graylog-web-plugin/plugin';

import Timestamp from 'components/common/Timestamp';
import { isDateTime } from 'util/DateTime';
import { getPriorityName } from 'logic/alerts/EventDefinitionPriorityEnum';

import InputField from './InputField';
import NodeField from './NodeField';
import StreamsField from './StreamsField';
import PercentageField from './PercentageField';
import EventDefinition from './EventDefinition';

const toStrings = (value: unknown) =>
  Array.isArray(value) ? value.filter((item) => item != null).map(String) : String(value);

const toStringOrNumber = (value: unknown) => (typeof value === 'number' ? value : String(value));

const FieldTypeValueRenderer: PluginExports['fieldTypeValueRenderer'] = [
  {
    type: 'date',
    render: (value, field, render) => (
      <Timestamp dateTime={isDateTime(value) ? value : undefined} render={render} field={field} format="complete" />
    ),
  },
  {
    type: 'boolean',
    render: (value, field, Component) => <Component value={String(value)} field={field} />,
  },
  { type: 'input', render: (value) => <InputField value={String(value)} /> },
  { type: 'node', render: (value) => <NodeField value={String(value)} /> },
  {
    type: 'streams',
    render: (value) => (value == null ? null : <StreamsField value={toStrings(value)} />),
  },
  { type: 'percentage', render: (value) => (value == null ? null : <PercentageField value={Number(value)} />) },
  {
    type: 'event-definition-id',
    render: (value) => (value == null ? null : <EventDefinition value={String(value)} />),
  },
  {
    type: 'priority',
    render: (value) => <span title={String(value)}>{getPriorityName(toStringOrNumber(value))}</span>,
  },
];

export default FieldTypeValueRenderer;
