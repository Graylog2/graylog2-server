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
import * as React from 'react';
import * as Immutable from 'immutable';
import { render } from 'wrappedTestingLibrary';

import mockComponent from 'helpers/mocking/MockComponent';
import asMock from 'helpers/mocking/AsMock';
import AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import Pivot from 'views/logic/aggregationbuilder/Pivot';
import Series from 'views/logic/aggregationbuilder/Series';
import AreaVisualizationConfig from 'views/logic/aggregationbuilder/visualizations/AreaVisualizationConfig';
import LineVisualizationConfig from 'views/logic/aggregationbuilder/visualizations/LineVisualizationConfig';
import ScatterVisualizationConfig from 'views/logic/aggregationbuilder/visualizations/ScatterVisualizationConfig';
import type { Rows } from 'views/logic/searchtypes/pivot/PivotHandler';
import TestStoreProvider from 'views/test/TestStoreProvider';
import useViewsPlugin from 'views/test/testViewsPlugin';
import TestFieldTypesContextProvider from 'views/components/contexts/TestFieldTypesContextProvider';
import GenericPlot from 'views/components/visualizations/GenericPlot';
import AreaVisualization from 'views/components/visualizations/area/AreaVisualization';
import BarVisualization from 'views/components/visualizations/bar/BarVisualization';
import LineVisualization from 'views/components/visualizations/line/LineVisualization';
import ScatterVisualization from 'views/components/visualizations/scatter/ScatterVisualization';

import { chartData } from '../ChartData';

jest.mock('../GenericPlot', () => jest.fn(mockComponent('GenericPlot')));

const row = (key: string, values: Array<[Array<string>, number | null]>): Rows[number] => ({
  key: [key],
  source: 'leaf',
  values: values.map(([valueKey, value]) => ({ key: valueKey, value, rollup: false, source: 'col-leaf' })),
});

const source = (limit = 15) => Pivot.createValues(['source'], { limit, skip_empty_values: false });

describe('Filling missing values', () => {
  const extract = (rows: Rows, metrics: Array<string>, columnPivots = [source()]) => {
    const widgetConfig = AggregationWidgetConfig.builder()
      .rowPivots([Pivot.createValues(['hour'])])
      .columnPivots(columnPivots)
      .series(metrics.map((metric) => Series.forFunction(metric)))
      .build();
    const charts = chartData(rows, {
      widgetConfig,
      chartType: 'scatter',
      formatTime: (time) => String(time),
      fillMissing: true,
    });

    return Object.fromEntries(charts.map(({ name, x, y }) => [name, Object.fromEntries(x.map((k, i) => [k, y[i]]))]));
  };

  it.each(['count()', 'card(user)', 'sum(bytes)', 'sumofsquares(bytes)', 'percentage(,COUNT)'])(
    'uses 0 for %s',
    (metric) => {
      const rows = [
        row('1', [
          [['a', metric], 1],
          [['b', metric], 2],
        ]),
        row('2', [[['a', metric], 3]]),
      ];

      expect(extract(rows, [metric])).toEqual({ a: { 1: 1, 2: 3 }, b: { 1: 2, 2: 0 } });
    },
  );

  it.each([
    'avg(bytes)',
    'min(bytes)',
    'max(bytes)',
    'stddev(bytes)',
    'variance(bytes)',
    'percentile(bytes,95)',
    'latest(bytes)',
  ])('does not add values for %s', (metric) => {
    const rows = [
      row('1', [
        [['a', metric], 1],
        [['b', metric], 2],
      ]),
      row('2', [[['a', metric], 3]]),
    ];

    expect(extract(rows, [metric])).toEqual({ a: { 1: 1, 2: 3 }, b: { 1: 2 } });
  });

  it('decides per metric if there are several', () => {
    const rows = [
      row('1', [
        [['a', 'count()'], 1],
        [['a', 'avg(bytes)'], 5],
      ]),
      row('2', []),
    ];

    expect(Object.values(extract(rows, ['count()', 'avg(bytes)']))).toEqual([{ 1: 1, 2: 0 }, { 1: 5 }]);
  });

  it('fills rows without any columns, except for percentages, which have no total there', () => {
    const rows = (metric: string) => [row('1', [[['a', metric], 1]]), row('2', []), row('3', [[['a', metric], 1]])];

    expect(extract(rows('count()'), ['count()'])).toEqual({ a: { 1: 1, 2: 0, 3: 1 } });
    expect(extract(rows('percentage(,COUNT)'), ['percentage(,COUNT)'])).toEqual({ a: { 1: 1, 3: 1 } });
  });

  it('does not add values in rows which reached the limit of the grouping', () => {
    const rows = [
      row('1', [
        [['a', 'count()'], 9],
        [['b', 'count()'], 8],
      ]),
      row('2', [
        [['a', 'count()'], 9],
        [['c', 'count()'], 8],
      ]),
      row('3', [[['a', 'count()'], 9]]),
    ];

    expect(extract(rows, ['count()'], [source(2)])).toEqual({
      a: { 1: 9, 2: 9, 3: 9 },
      b: { 1: 8, 3: 0 },
      c: { 2: 8, 3: 0 },
    });
  });

  it('considers the limit of each nested grouping', () => {
    const rows = [
      row('1', [
        [['a', 'x', 'count()'], 1],
        [['b', 'y', 'count()'], 2],
      ]),
      row('2', [
        [['a', 'z', 'count()'], 3],
        [['b', 'y', 'count()'], 4],
      ]),
      row('3', [[['b', 'y', 'count()'], 5]]),
    ];
    const level = Pivot.createValues(['level'], { limit: 1, skip_empty_values: false });
    const [ax, by, az] = Object.values(extract(rows, ['count()'], [source(), level]));

    // In row 2, "x" can be missing because "a" only returns one level. In row 3, there is no "a" at all.
    expect(ax).toEqual({ 1: 1, 3: 0 });
    expect(by).toEqual({ 1: 2, 2: 4, 3: 5 });
    expect(az).toEqual({ 2: 3, 3: 0 });
  });

  describe('in visualizations', () => {
    useViewsPlugin();

    const plottedValues = (
      Visualization: React.ComponentType<React.ComponentProps<typeof LineVisualization>>,
      visualization: string,
      visualizationConfig?: any,
    ) => {
      const config = AggregationWidgetConfig.builder()
        .visualization(visualization)
        .visualizationConfig(visualizationConfig)
        .rowPivots([Pivot.create(['timestamp'], 'time', { interval: { type: 'auto', scaling: 1 } })])
        .columnPivots([source()])
        .series([Series.forFunction('count()')])
        .build();
      const rows = [
        row('2026-08-31T19:01:00.000Z', [[['a', 'count()'], 1]]),
        row('2026-08-31T19:02:00.000Z', []),
        row('2026-08-31T19:03:00.000Z', [[['a', 'count()'], 2]]),
      ];

      render(
        <TestStoreProvider>
          <TestFieldTypesContextProvider>
            <Visualization
              config={config}
              data={{ chart: rows }}
              effectiveTimerange={{
                type: 'absolute',
                from: '2026-08-31T19:00:00.000Z',
                to: '2026-08-31T19:05:00.000Z',
              }}
              setLoadingState={() => {}}
              fields={Immutable.List()}
              height={1024}
              onChange={() => {}}
              toggleEdit={() => {}}
              width={800}
            />
          </TestFieldTypesContextProvider>
        </TestStoreProvider>,
      );

      return asMock(GenericPlot).mock.calls.at(-1)[0].chartData[0].y;
    };

    it.each([
      ['line', LineVisualization, LineVisualizationConfig.create('linear', 'logarithmic')],
      ['area', AreaVisualization, AreaVisualizationConfig.create('linear', 'logarithmic')],
      ['scatter', ScatterVisualization, ScatterVisualizationConfig.create('logarithmic')],
    ])('fills gaps in %s charts, unless the axis is logarithmic', (type, Visualization, logarithmicConfig) => {
      expect(plottedValues(Visualization, type)).toEqual([1, 0, 2]);
      expect(plottedValues(Visualization, type, logarithmicConfig)).toEqual([1, 2]);
    });

    it('does not change bar charts', () => {
      expect(plottedValues(BarVisualization, 'bar')).toEqual([1, 2]);
    });
  });
});
