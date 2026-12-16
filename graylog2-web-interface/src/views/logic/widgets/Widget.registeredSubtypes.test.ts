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
import 'views/bindings';
import 'views/test/TestWidget';

import AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';

import Widget from './Widget';
import TextWidgetConfig from './TextWidgetConfig';

const configs: { [type: string]: unknown } = {
  aggregation: AggregationWidgetConfig.builder().build().toJSON(),
  messages: {
    fields: [],
    show_message_row: false,
    show_summary: false,
    decorators: [],
    sort: [{ type: 'pivot', field: 'timestamp', direction: 'Descending' }],
  },
  events: { fields: [], filters: [], sort: { field: 'timestamp', direction: 'Descending' }, mode: 'list' },
  text: TextWidgetConfig.empty().toJSON(),
};

const state = { id: 'w1', streams: [], stream_categories: [] } as any;

// Registered subtypes deserialize through their own `fromJSON` and copy through their own builder,
// so each of them has to pass the empty state along.
describe('Widget registered subtypes', () => {
  const types = Object.keys(Widget.__registrations);

  it('are available', () => {
    expect(types).toEqual(expect.arrayContaining(['aggregation', 'messages', 'events', 'text', 'test-widget']));
  });

  describe.each(types)('%s', (type) => {
    const widget = () => Widget.fromJSON({ ...state, type, config: configs[type] ?? {}, empty_state: '**empty**' });

    it('keeps the empty state when loading and saving', () => {
      expect(widget().emptyState).toBe('**empty**');
      expect(widget().toJSON().empty_state).toBe('**empty**');
    });

    it('keeps the empty state when copying', () => {
      expect(widget().toBuilder().build().emptyState).toBe('**empty**');
      expect(widget().duplicate('other-id').emptyState).toBe('**empty**');
      expect(widget().withDescription('description').emptyState).toBe('**empty**');
    });

    it('sets and removes the empty state', () => {
      expect(widget().withEmptyState('other').emptyState).toBe('other');
      expect(widget().withEmptyState(undefined).emptyState).toBeUndefined();
    });
  });
});
