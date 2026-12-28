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
import flatten from 'lodash/flatten';
import flow from 'lodash/flow';
import isEqual from 'lodash/isEqual';
import set from 'lodash/set';
import type { PieData, ScatterData } from 'plotly.js';

import type { Key, Leaf, Row, Rows, Value } from 'views/logic/searchtypes/pivot/PivotHandler';
import type AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import type { DateTime, DateTimeFormats } from 'util/DateTime';
import { humanSeparator } from 'views/Constants';
import { createCompositeKey, splitCompositeKey } from 'views/logic/compositeKey';

import type { KeyMapper } from './TransformKeys';
import transformKeys from './TransformKeys';
import fillMissingValues from './fillMissingValues';

export type ChartDefinition = Partial<Omit<ScatterData, 'type' | 'colorbar' | 'offsetgroup' | 'textposition'>> & {
  type: string;
  name: string;
  x?: Array<string>;
  y?: Array<any>;
  z?: Array<Array<any>>;
  fill?: string;
  line?: { shape: string };
  hovertemplate?: string;
  mode?: string;
  opacity?: number;
  text?: string[];
  marker?: {
    size: number;
    color: string;
  };
  customdata?: any;
  colorscale?: string;
  colorbar?: { tickfont: { color: string } };
  reversescale?: boolean;
  zmin?: number;
  zmax?: number;
  originalName: string;
  meta?: string;
  yaxis?: string;
  hole?: number;
  sort?: boolean;
  direction?: 'clockwise' | 'counterclockwise';
  labels?: Array<string>;
  originalLabels?: Array<string>;
  domain?: { x: [number, number]; y: [number, number] };
  offsetgroup?: string | number;
  textposition?: ScatterData['textposition'] | PieData['textposition'];
  automargin?: boolean;
  width?: number;
  offset?: number;
  fullPath?: string;
  values?: unknown[];
};

type FullTracePath = string;
export type ChartData = [any, Array<Key>, Array<any>, Array<Array<any>>, FullTracePath?];
export type ExtractedSeries = Array<ChartData>;
export type ValuesBySeries = { [key: string]: Array<number> };

export type KeyJoiner = (keys: Array<any>) => string;

type ChartType = string;

type ChartInput = {
  type: ChartType;
  name: string;
  originalName: string;
  labels: Array<string>;
  values: Array<any>;
  data: Array<Array<any>>;
  idx: number;
  total: number;
  config: AggregationWidgetConfig;
  fullPath: FullTracePath;
};
export type Generator = (chartInput: ChartInput) => ChartDefinition;

const _defaultKeyJoiner = (keys: Array<any>) => createCompositeKey(keys);

const _defaultChartGenerator = ({ type, name, labels, values, originalName }: ChartInput): ChartDefinition => ({
  type,
  name,
  x: labels,
  y: values,
  originalName,
});

export const flattenLeafs = (
  leafs: Array<Leaf>,
  matcher: (value: Value) => boolean = ({ source }) => source.endsWith('leaf'),
): Array<any> => flatten(leafs.map((l) => l.values.filter((value) => matcher(value)).map((v) => [l.key, v])));

export const formatSeries = ({
  valuesBySeries = {},
  xLabels = [],
  seriesFullTracePathMapper = {},
}: {
  valuesBySeries: ValuesBySeries;
  xLabels: Array<any>;
  seriesFullTracePathMapper: Record<string, FullTracePath>;
}): ExtractedSeries =>
  Object.keys(valuesBySeries).map((value) => [
    value,
    xLabels,
    valuesBySeries[value],
    [],
    seriesFullTracePathMapper[value],
  ]);

const isLeaf = (row: Row): row is Leaf => row.source === 'leaf';

export const getLeafsFromRows = (rows: Rows): Array<Leaf> => rows.filter(isLeaf);

export const getXLabelsFromLeafs = (leafs: Array<Leaf>): Array<Array<Key>> => leafs.map(({ key }) => key);

export const extractSeries =
  (
    keyJoiner: KeyJoiner = _defaultKeyJoiner,
    leafValueMatcher: (value: Value) => boolean = undefined,
    omitEmptyBuckets: boolean = false,
  ) =>
  (results: Rows) => {
    const leafs = getLeafsFromRows(results);
    const xLabels = getXLabelsFromLeafs(leafs);
    const flatLeafs = flattenLeafs(leafs, leafValueMatcher);
    const valuesBySeries = {};
    const seriesFullTracePathMapper: Record<string, FullTracePath> = {};

    flatLeafs.forEach(([key, value]) => {
      const joinedKey = keyJoiner(value.key);
      const targetIdx = xLabels.findIndex((l) => isEqual(l, key));

      if (omitEmptyBuckets && value.empty) {
        // Keeping the series without a value retains its label.
        valuesBySeries[joinedKey] ??= [];
        seriesFullTracePathMapper[joinedKey] = _defaultKeyJoiner(value.key);
      } else if (value.value !== null && value.value !== undefined) {
        set(valuesBySeries, [joinedKey, targetIdx], value.value);
        seriesFullTracePathMapper[joinedKey] = _defaultKeyJoiner(value.key);
      }
    });

    return { valuesBySeries, xLabels, seriesFullTracePathMapper };
  };

export const generateChart = (
  chartType: ChartType,
  generator: Generator = _defaultChartGenerator,
  config: AggregationWidgetConfig = undefined,
  mapKeys: KeyMapper = (key) => key,
): ((results: ExtractedSeries) => Array<ChartDefinition>) => {
  const columnFields = config.columnPivots.flatMap((pivot) => pivot.fields);

  return (results: ExtractedSeries) => {
    const allCharts = results.map(([value, x, values, z, fullPath]) => ({
      type: chartType,
      name: splitCompositeKey(value)
        .map((key, idx) => (columnFields[idx] ? mapKeys(key, columnFields[idx]) : key))
        .join(humanSeparator),
      labels: x.map((key) => createCompositeKey(key)),
      values,
      data: z,
      originalName: value,
      fullPath,
    }));

    return allCharts.map((args, idx) => generator({ ...args, idx, total: allCharts.length, config }));
  };
};

export const removeNulls = (): ((series: ExtractedSeries) => ExtractedSeries) => (results: ExtractedSeries) =>
  results.map(([name, keys, values, z, fullName]) => {
    const nullIndices = Array.from(values).reduce(
      (indices, value, index) => (value === null || value === undefined ? [...indices, index] : indices),
      [],
    );
    const newKeys = keys.filter((_, idx) => !nullIndices.includes(idx));
    const newValues = values.filter((_, idx) => !nullIndices.includes(idx));

    return [name, newKeys, newValues, z, fullName];
  });

const doNotSuffixTraceForSingleSeries = (keys: Array<Key>) =>
  keys.length > 1 ? createCompositeKey(keys.slice(0, -1)) : keys[0];

export type ChartDataConfig = {
  widgetConfig: AggregationWidgetConfig;
  chartType: ChartType;
  generator?: Generator;
  seriesFormatter?: (values: { valuesBySeries: ValuesBySeries; xLabels: Array<any> }) => ExtractedSeries;
  leafValueMatcher?: (value: Value) => boolean;
  omitEmptyBuckets?: boolean;
  fillMissing?: boolean;
  formatTime: (time: DateTime, format?: DateTimeFormats) => string;
  mapKeys?: (key: Key, field: string) => Key;
};

export const chartData = (
  data: Rows,
  {
    chartType,
    widgetConfig: config,
    generator = _defaultChartGenerator,
    seriesFormatter: customSeriesFormatter = formatSeries,
    leafValueMatcher,
    omitEmptyBuckets = false,
    fillMissing = false,
    formatTime,
    mapKeys,
  }: ChartDataConfig,
): Array<ChartDefinition> => {
  const { rowPivots, columnPivots, series } = config;
  const keyJoiner = series.length === 1 ? doNotSuffixTraceForSingleSeries : _defaultKeyJoiner;

  const extractAndFillSeries = (rows: Rows) => {
    const extracted = extractSeries(keyJoiner, leafValueMatcher, omitEmptyBuckets)(rows);

    return fillMissing
      ? {
          ...extracted,
          valuesBySeries: fillMissingValues(getLeafsFromRows(rows), extracted.valuesBySeries, config, keyJoiner),
        }
      : extracted;
  };

  return flow([
    transformKeys(rowPivots, columnPivots, formatTime),
    extractAndFillSeries,
    customSeriesFormatter,
    removeNulls(),
    generateChart(chartType, generator, config, mapKeys),
  ])(data);
};
