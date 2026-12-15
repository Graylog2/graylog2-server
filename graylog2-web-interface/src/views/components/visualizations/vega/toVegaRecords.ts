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
import type { Rows } from 'views/logic/searchtypes/pivot/PivotHandler';

export type VegaRecord = Record<string, unknown>;

const fieldsOf = (pivots: AggregationWidgetConfig['rowPivots']) => pivots.flatMap((pivot) => pivot.fields);

const toEntries = (fields: Array<string>, keys: Array<unknown>) =>
  fields.map((field, index) => [field, keys[index]] as const);

/**
 * One record per row and combination of column values, with a property for every group-by field
 * and every metric, e.g. `{ source: 'a', action: 'login', 'count()': 42 }`.
 */
const toVegaRecords = (rows: Rows | undefined, config: AggregationWidgetConfig): Array<VegaRecord> => {
  const rowFields = fieldsOf(config.rowPivots);
  const columnFields = fieldsOf(config.columnPivots);

  return (rows ?? []).flatMap((row) => {
    if (row.source !== 'leaf') return [];

    const rowEntries = toEntries(rowFields, row.key);
    const columnGroups = new Map<string, { columnKeys: Array<unknown>; metrics: Array<[string, unknown]> }>();

    row.values.forEach((value) => {
      if (value.source !== 'col-leaf' && value.source !== 'row-leaf') return;
      if (value.key.length !== columnFields.length + 1) return;
      if (columnFields.length > 0 && value.rollup) return;

      const columnKeys = value.key.slice(0, -1);
      const groupKey = JSON.stringify(columnKeys);
      const group = columnGroups.get(groupKey) ?? { columnKeys, metrics: [] };

      group.metrics.push([value.key[value.key.length - 1], value.value]);
      columnGroups.set(groupKey, group);
    });

    if (columnGroups.size === 0) return [Object.fromEntries(rowEntries)];

    return [...columnGroups.values()].map(({ columnKeys, metrics }) =>
      Object.fromEntries([...rowEntries, ...toEntries(columnFields, columnKeys), ...metrics]),
    );
  });
};

export default toVegaRecords;
