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
import Widget from './Widget';

const state = { id: 'w1', type: 'unregistered-type', config: {}, streams: [], stream_categories: [] } as any;

describe('Widget empty state', () => {
  const widget = Widget.fromJSON(state);

  it('emptyStateSurvivesJsonRoundTrip', () => {
    expect(Widget.fromJSON({ ...state, empty_state: 'x' }).toJSON().empty_state).toBe('x');
  });

  it('equalsDetectsEmptyStateChange', () => {
    expect(widget.withEmptyState('a').equals(widget.withEmptyState('b'))).toBe(false);
    expect(widget.withEmptyState('a').equals(widget.withEmptyState('a'))).toBe(true);
  });

  it('duplicateKeepsEmptyState', () => {
    expect(widget.withEmptyState('x').duplicate('new-id').emptyState).toBe('x');
  });

  it('toBuilderKeepsEmptyState', () => {
    expect(widget.withEmptyState('x').toBuilder().build().emptyState).toBe('x');
  });

  it('normalizesNullEmptyStateToUndefined', () => {
    const fromServer = Widget.fromJSON({ ...state, empty_state: null });

    expect(fromServer.emptyState).toBeUndefined();
    expect(fromServer.toJSON().empty_state).toBeUndefined();
    expect(fromServer.toBuilder().build().emptyState).toBeUndefined();
  });

  it('equalsTreatsNullAndUndefinedEmptyStateAlike', () => {
    expect(Widget.fromJSON({ ...state, empty_state: null }).equals(widget.withEmptyState(undefined))).toBe(true);
  });
});
