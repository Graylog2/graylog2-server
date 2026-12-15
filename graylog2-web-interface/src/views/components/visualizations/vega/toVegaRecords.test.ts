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
import AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import Pivot from 'views/logic/aggregationbuilder/Pivot';
import Series from 'views/logic/aggregationbuilder/Series';
import type { Rows } from 'views/logic/searchtypes/pivot/PivotHandler';

import toVegaRecords from './toVegaRecords';

const configWith = (rowFields: Array<string>, columnFields: Array<string> = []) =>
  AggregationWidgetConfig.builder()
    .rowPivots([Pivot.createValues(rowFields)])
    .columnPivots(columnFields.length ? [Pivot.createValues(columnFields)] : [])
    .series([Series.forFunction('count()'), Series.forFunction('avg(took_ms)')])
    .visualization('vega')
    .build();

describe('toVegaRecords', () => {
  it('creates one record per row with group-by fields and metrics', () => {
    const rows: Rows = [
      {
        source: 'leaf',
        key: ['a', 'login'],
        values: [
          { source: 'row-leaf', key: ['count()'], value: 3, rollup: true },
          { source: 'row-leaf', key: ['avg(took_ms)'], value: 12.5, rollup: true },
        ],
      },
      { source: 'non-leaf', key: ['b'], values: [{ source: 'row-inner', key: ['count()'], value: 7, rollup: true }] },
      {
        source: 'leaf',
        key: ['b', 'logout'],
        values: [{ source: 'row-leaf', key: ['count()'], value: 7, rollup: true }],
      },
    ];

    expect(toVegaRecords(rows, configWith(['source', 'action']))).toEqual([
      { source: 'a', action: 'login', 'count()': 3, 'avg(took_ms)': 12.5 },
      { source: 'b', action: 'logout', 'count()': 7 },
    ]);
  });

  it('creates one record per combination of column values and skips rollups', () => {
    const rows: Rows = [
      {
        source: 'leaf',
        key: ['a'],
        values: [
          { source: 'col-leaf', key: ['GET', 'count()'], value: 2, rollup: false },
          { source: 'col-leaf', key: ['GET', 'avg(took_ms)'], value: 10, rollup: false },
          { source: 'col-leaf', key: ['POST', 'count()'], value: 1, rollup: false },
          { source: 'row-leaf', key: ['count()'], value: 3, rollup: true },
        ],
      },
    ];

    expect(toVegaRecords(rows, configWith(['source'], ['method']))).toEqual([
      { source: 'a', method: 'GET', 'count()': 2, 'avg(took_ms)': 10 },
      { source: 'a', method: 'POST', 'count()': 1 },
    ]);
  });

  it('returns no records without data', () => {
    expect(toVegaRecords(undefined, configWith(['source']))).toEqual([]);
  });
});
