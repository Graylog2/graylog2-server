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
import type AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import type EventsWidgetConfig from 'views/logic/widgets/events/EventsWidgetConfig';
import type MessagesWidgetConfig from 'views/logic/widgets/MessagesWidgetConfig';
import type TextWidgetConfig from 'views/logic/widgets/TextWidgetConfig';

// Maps widget types to their config types. Plugins add their widget types through declaration merging.
export interface WidgetTypes {
  aggregation: AggregationWidgetConfig;
  events: EventsWidgetConfig;
  messages: MessagesWidgetConfig;
  text: TextWidgetConfig;
}

export type WidgetType = keyof WidgetTypes;
