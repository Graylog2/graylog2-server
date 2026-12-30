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
import { render } from 'wrappedTestingLibrary';
import * as Immutable from 'immutable';

import mockComponent from 'helpers/mocking/MockComponent';
import asMock from 'helpers/mocking/AsMock';
import AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import Pivot from 'views/logic/aggregationbuilder/Pivot';
import Series from 'views/logic/aggregationbuilder/Series';
import TestStoreProvider from 'views/test/TestStoreProvider';
import useViewsPlugin from 'views/test/testViewsPlugin';
import TestFieldTypesContextProvider from 'views/components/contexts/TestFieldTypesContextProvider';
import GenericPlot from 'views/components/visualizations/GenericPlot';
import type { Rows, RowTimeInterval } from 'views/logic/searchtypes/pivot/PivotHandler';

import OriginalBarVisualization from '../BarVisualization';

jest.mock('../../GenericPlot', () => jest.fn(mockComponent('GenericPlot')));

const BarVisualization = ({ ...props }: React.ComponentProps<typeof OriginalBarVisualization>) => (
  <TestStoreProvider>
    <TestFieldTypesContextProvider>
      <OriginalBarVisualization {...props} />
    </TestFieldTypesContextProvider>
  </TestStoreProvider>
);

const row = (key: string, value: number) => ({
  key: [key],
  values: [{ key: ['count()'], value, rollup: true, source: 'row-leaf' }],
  source: 'leaf',
});

const data = {
  chart: [row('2026-03-01T00:00:00.000Z', 10), row('2026-04-01T00:00:00.000Z', 20)] as unknown as Rows,
};
const effectiveTimerange = {
  type: 'absolute',
  from: '2026-03-10T00:00:00.000Z',
  to: '2026-04-20T00:00:00.000Z',
} as const;
const monthly: RowTimeInterval = { quantity: 1, unit: 'M', timezone: 'UTC', all_messages: false };

const configFor = (field: string) =>
  AggregationWidgetConfig.builder()
    .visualization('bar')
    .rowPivots([Pivot.create([field], 'time', { interval: { type: 'auto', scaling: 1 } })])
    .series([Series.forFunction('count()')])
    .build();

const renderBars = (field: string, rowTimeInterval?: RowTimeInterval) =>
  render(
    <BarVisualization
      config={configFor(field)}
      data={data}
      effectiveTimerange={effectiveTimerange}
      rowTimeInterval={rowTimeInterval}
      setLoadingState={() => {}}
      fields={Immutable.List()}
      height={1024}
      onChange={() => {}}
      toggleEdit={() => {}}
      width={800}
    />,
  );

const plotProps = () => asMock(GenericPlot).mock.calls.at(-1)[0];

describe('BarVisualization', () => {
  useViewsPlugin();

  beforeEach(() => {
    asMock(GenericPlot).mockClear();
  });

  it('aligns timestamp bars to buckets computed in the backend time zone', () => {
    renderBars('timestamp', monthly);

    const { layout, chartData } = plotProps();

    expect(layout.xaxis.range).toEqual(['2026-03-01T01:00:00.000+01:00', '2026-05-01T02:00:00.000+02:00']);
    expect(chartData[0]).toMatchObject({ xperiod: 'M1', xperiodalignment: 'middle' });
    expect(chartData[0].marker.opacity[0]).toBeCloseTo(22 / 31, 4);
    expect(chartData[0].marker.opacity[1]).toBeCloseTo(19 / 30);
  });

  it('keeps the effective time range when no row time interval is returned', () => {
    renderBars('timestamp');

    const { layout, chartData } = plotProps();

    expect(layout.xaxis.range).toEqual(['2026-03-10T01:00:00.000+01:00', '2026-04-20T02:00:00.000+02:00']);
    expect(chartData[0]).not.toHaveProperty('offset');
  });

  it('does not align bars grouped by another date field', () => {
    renderBars('created_at', monthly);

    expect(plotProps().chartData[0]).not.toHaveProperty('offset');
  });
});
