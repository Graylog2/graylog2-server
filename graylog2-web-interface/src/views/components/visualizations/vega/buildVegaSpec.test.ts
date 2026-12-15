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
import buildVegaSpec, { parseVegaSpec, VEGA_DATA_NAME } from './buildVegaSpec';

const values = [{ source: 'a', 'count()': 3 }];

describe('parseVegaSpec', () => {
  it('parses a JSON object', () => {
    expect(parseVegaSpec('{"marks": []}')).toEqual({ spec: { marks: [] } });
  });

  it('rejects invalid JSON', () => {
    expect(parseVegaSpec('{"marks": ').error).toMatch(/^The Vega specification is no valid JSON/);
  });

  it('rejects JSON which is no object', () => {
    expect(parseVegaSpec('[]').error).toBe('The Vega specification must be a JSON object.');
  });
});

describe('buildVegaSpec', () => {
  it('adds the aggregation data set and sizes the chart to the widget', () => {
    const spec = buildVegaSpec({ width: 500, height: 200, data: [{ name: 'other', values: [] }] }, values, 300, 100);

    expect(spec).toEqual({
      autosize: { type: 'fit', contains: 'padding' },
      width: 300,
      height: 100,
      data: [
        { name: VEGA_DATA_NAME, values },
        { name: 'other', values: [] },
      ],
    });
  });

  it('fills an existing aggregation data set and keeps its transforms', () => {
    const transform = [{ type: 'filter' as const, expr: 'datum.source !== null' }];
    const spec = buildVegaSpec(
      { autosize: 'none', data: [{ name: VEGA_DATA_NAME, url: 'data/cars.json', transform }] },
      values,
      300,
      100,
    );

    expect(spec.autosize).toBe('none');
    expect(spec.data).toEqual([{ name: VEGA_DATA_NAME, transform, values }]);
  });
});
