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
import EventsWidget from './EventsWidget';
import EventsWidgetConfig from './EventsWidgetConfig';

describe('EventsWidget empty state', () => {
  const json = {
    id: 'w1',
    type: EventsWidget.type,
    config: JSON.parse(JSON.stringify(EventsWidgetConfig.createDefault())),
    streams: [],
    stream_categories: [],
    empty_state: 'hello',
  } as any;

  it('round-trips empty_state through toBuilder and toJSON', () => {
    expect(EventsWidget.fromJSON(json).toBuilder().build().toJSON().empty_state).toBe('hello');
  });

  it('equals detects an empty state change', () => {
    const widget = EventsWidget.fromJSON(json);

    expect(widget.equals(widget.withEmptyState('changed'))).toBe(false);
    expect(widget.equals(widget.withEmptyState('hello'))).toBe(true);
  });
});
