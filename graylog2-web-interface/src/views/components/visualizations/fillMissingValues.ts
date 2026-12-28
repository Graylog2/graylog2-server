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
import set from 'lodash/set';

import type { ColLeaf, Key, Leaf } from 'views/logic/searchtypes/pivot/PivotHandler';
import type AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import type { ValuesConfigType } from 'views/logic/aggregationbuilder/Pivot';
import type Pivot from 'views/logic/aggregationbuilder/Pivot';
import { DateType } from 'views/logic/aggregationbuilder/Pivot';
import { parseSeries } from 'views/logic/aggregationbuilder/Series';
import { createCompositeKey } from 'views/logic/compositeKey';
import { DEFAULT_PIVOT_LIMIT } from 'views/Constants';

type ValuesBySeries = { [key: string]: Array<number> };

// Metrics which are 0 when there are no messages. All others, e.g. an average, have no value in this case.
const ADDITIVE_METRICS = ['count', 'card', 'sum', 'sumofsquares'];

const isColLeaf = (value: Leaf['values'][number]): value is ColLeaf => value.source === 'col-leaf';

const hasReachedLimit = ({ type, config }: Pivot, valueCount: number) =>
  type !== DateType && valueCount >= ((config as ValuesConfigType)?.limit ?? DEFAULT_PIVOT_LIMIT);

const groupValuesByParent = (columnKeys: Array<Array<Key>>, columnPivots: Array<Pivot>) => {
  const valuesByParent = new Map<string, Set<string>>();

  columnKeys.forEach((key) => {
    let start = 0;

    columnPivots.forEach(({ fields }) => {
      const end = start + fields.length;
      const parent = createCompositeKey(key.slice(0, start));
      const values = valuesByParent.get(parent) ?? new Set();

      valuesByParent.set(parent, values.add(createCompositeKey(key.slice(start, end))));
      start = end;
    });
  });

  return valuesByParent;
};

// A column which is missing in a row can still have messages if the limit of the grouping has been reached there.
const mayBeCutOffByLimit = (
  columnKey: Array<Key>,
  valuesByParent: Map<string, Set<string>>,
  columnPivots: Array<Pivot>,
) => {
  let start = 0;

  for (const pivot of columnPivots) {
    const end = start + pivot.fields.length;
    const values = valuesByParent.get(createCompositeKey(columnKey.slice(0, start))) ?? new Set();

    if (!values.has(createCompositeKey(columnKey.slice(start, end)))) {
      return hasReachedLimit(pivot, values.size);
    }

    start = end;
  }

  return false;
};

/*
 * Rows only contain the columns they have messages for. This adds a value of 0 for the missing ones,
 * if the metric is known to be 0 there.
 */
const fillMissingValues = (
  leafs: Array<Leaf>,
  valuesBySeries: ValuesBySeries,
  { columnPivots, series }: AggregationWidgetConfig,
  keyJoiner: (key: Array<Key>) => string,
) => {
  const metricTypes = Object.fromEntries(
    series.map(({ effectiveName, function: fn }) => [effectiveName, parseSeries(fn)?.type]),
  );
  const columns = new Map(
    leafs.flatMap(({ values }) => values.filter(isColLeaf).map(({ key }) => [keyJoiner(key), key] as const)),
  );
  const seenRows = new Set<string>();

  leafs.forEach(({ key: rowKey, values }, rowIndex) => {
    const joinedRowKey = createCompositeKey(rowKey);

    // Values of rows with the same key are all assigned to the first one.
    if (seenRows.has(joinedRowKey)) {
      return;
    }

    seenRows.add(joinedRowKey);

    const colLeafs = values.filter(isColLeaf);
    const valuesByParent = groupValuesByParent(
      colLeafs.map(({ key }) => key),
      columnPivots,
    );
    // A percentage is relative to the total of the row, so it is only 0 if the row has a total.
    const metricsWithTotal = new Set(
      colLeafs.filter(({ value }) => Number.isFinite(value)).map(({ key }) => key[key.length - 1]),
    );

    columns.forEach((columnKey, joinedKey) => {
      const metric = columnKey[columnKey.length - 1];
      const metricType = metricTypes[metric];
      const isZeroWithoutMessages =
        ADDITIVE_METRICS.includes(metricType) || (metricType === 'percentage' && metricsWithTotal.has(metric));

      if (
        isZeroWithoutMessages &&
        valuesBySeries[joinedKey] &&
        valuesBySeries[joinedKey][rowIndex] === undefined &&
        !mayBeCutOffByLimit(columnKey, valuesByParent, columnPivots)
      ) {
        set(valuesBySeries, [joinedKey, rowIndex], 0);
      }
    });
  });

  return valuesBySeries;
};

export default fillMissingValues;
