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
import {
  emptyAggregationResult,
  emptyEventsResult,
  emptyMessagesResult,
  isEmptyAggregationResult,
  isEmptyEventsResult,
  isEmptyMessagesResult,
} from './isEmptyResult';

describe('isEmptyAggregationResult', () => {
  const row = { key: ['a'], values: [] };

  it('is empty when total and rows are both empty', () => {
    expect(isEmptyAggregationResult({ chart: { total: 0, rows: [] } })).toBe(true);
  });

  it('is empty when there are matching messages but no rows', () => {
    expect(isEmptyAggregationResult({ chart: { total: 5, rows: [] } })).toBe(true);
  });

  it('is empty when there are rows but no matching messages', () => {
    expect(isEmptyAggregationResult({ chart: { total: 0, rows: [row] } })).toBe(true);
  });

  it('is not empty when there are matching messages and rows', () => {
    expect(isEmptyAggregationResult({ chart: { total: 5, rows: [row] } })).toBe(false);
  });

  it('is not empty when only one of two results is empty', () => {
    expect(
      isEmptyAggregationResult({ first: { total: 0, rows: [] }, second: { total: 5, rows: [row] } }),
    ).toBe(false);
  });

  it('is empty when both results are empty', () => {
    expect(isEmptyAggregationResult({ first: { total: 0, rows: [] }, second: { total: 3, rows: [] } })).toBe(true);
  });

  it('is not empty when there are no results at all', () => {
    expect(isEmptyAggregationResult({})).toBe(false);
  });

  it('is not empty for undefined and null', () => {
    expect(isEmptyAggregationResult(undefined)).toBe(false);
    expect(isEmptyAggregationResult(null)).toBe(false);
  });

  it('is not empty for non-object input', () => {
    expect(isEmptyAggregationResult(42)).toBe(false);
    expect(isEmptyAggregationResult('text')).toBe(false);
  });

  it('is not empty when total is missing but rows are present', () => {
    expect(isEmptyAggregationResult({ chart: { rows: [row] } })).toBe(false);
  });

  it('is empty when total is missing and there are no rows', () => {
    expect(isEmptyAggregationResult({ chart: { rows: [] } })).toBe(true);
  });

  it('does not throw for a malformed result entry', () => {
    expect(() => isEmptyAggregationResult({ chart: null })).not.toThrow();
    expect(isEmptyAggregationResult({ chart: null })).toBe(false);
  });

  it('is not empty for a number widget with a total and a single row whose value is zero', () => {
    expect(isEmptyAggregationResult({ chart: { total: 12, rows: [{ key: [], values: [{ value: 0 }] }] } })).toBe(false);
  });
});

describe('isEmptyMessagesResult', () => {
  it('is empty when the total is zero', () => {
    expect(isEmptyMessagesResult({ total: 0 })).toBe(true);
  });

  it('is not empty when the total is greater than zero', () => {
    expect(isEmptyMessagesResult({ total: 3 })).toBe(false);
  });

  it('is not empty for undefined and an empty object', () => {
    expect(isEmptyMessagesResult(undefined)).toBe(false);
    expect(isEmptyMessagesResult({})).toBe(false);
  });
});

describe('isEmptyEventsResult', () => {
  it('is empty when the total results are zero', () => {
    expect(isEmptyEventsResult({ totalResults: 0 })).toBe(true);
  });

  it('is not empty when the total results are greater than zero', () => {
    expect(isEmptyEventsResult({ totalResults: 2 })).toBe(false);
  });

  it('is not empty for undefined and an empty object', () => {
    expect(isEmptyEventsResult(undefined)).toBe(false);
    expect(isEmptyEventsResult({})).toBe(false);
  });
});

describe('empty results', () => {
  it('are recognized as empty by the predicate of their widget type', () => {
    expect(isEmptyAggregationResult(emptyAggregationResult())).toBe(true);
    expect(isEmptyMessagesResult(emptyMessagesResult())).toBe(true);
    expect(isEmptyEventsResult(emptyEventsResult())).toBe(true);
  });

  it('of an aggregation has the effective time range which the visualizations read', () => {
    const { effective_timerange: timerange } = emptyAggregationResult().chart;

    expect(timerange.type).toBe('absolute');
    expect(new Date(timerange.from).getTime()).toBeLessThan(new Date(timerange.to).getTime());
  });
});
