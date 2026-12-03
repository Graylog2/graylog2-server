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
import AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import Pivot from 'views/logic/aggregationbuilder/Pivot';
import Series from 'views/logic/aggregationbuilder/Series';
import TestStoreProvider from 'views/test/TestStoreProvider';
import useViewsPlugin from 'views/test/testViewsPlugin';
import TestFieldTypesContextProvider, {
  SimpleFieldTypesContextProvider,
} from 'views/components/contexts/TestFieldTypesContextProvider';
import FieldTypeMapping from 'views/logic/fieldtypes/FieldTypeMapping';
import type FieldType from 'views/logic/fieldtypes/FieldType';
import { FieldTypes } from 'views/logic/fieldtypes/FieldType';
import asMock from 'helpers/mocking/AsMock';
import GenericPlot from 'views/components/visualizations/GenericPlot';

import { effectiveTimerange, simpleChartData } from './AreaVisualization.fixtures';

import OriginalAreaVisualization from '../AreaVisualization';

jest.mock('../../GenericPlot', () => jest.fn(mockComponent('GenericPlot')));

const AreaVisualization = ({ ...props }: React.ComponentProps<typeof OriginalAreaVisualization>) => (
  <TestStoreProvider>
    <TestFieldTypesContextProvider>
      <OriginalAreaVisualization {...props} />
    </TestFieldTypesContextProvider>
  </TestStoreProvider>
);

describe('AreaVisualization', () => {
  useViewsPlugin();

  beforeEach(() => {
    asMock(GenericPlot).mockClear();
  });

  it('generates correct props for plot component', () => {
    const config = AggregationWidgetConfig.builder()
      .visualization('area')
      .columnPivots([])
      .rowPivots([Pivot.create(['timestamp'], 'time', { interval: { type: 'timeunit', unit: 'minutes', value: 10 } })])
      .series([Series.forFunction('avg(nf_bytes)'), Series.forFunction('sum(nf_pkts)')])
      .build();

    render(
      <AreaVisualization
        config={config}
        data={simpleChartData}
        effectiveTimerange={effectiveTimerange}
        setLoadingState={() => {}}
        fields={Immutable.List()}
        height={1024}
        onChange={() => {}}
        toggleEdit={() => {}}
        width={800}
      />,
    );

    expect(GenericPlot).toHaveBeenCalledWith(
      expect.objectContaining({
        layout: expect.objectContaining({
          xaxis: expect.objectContaining({
            range: ['2019-11-28T16:21:00.486+01:00', '2019-11-28T16:25:57.000+01:00'],
            type: 'date',
            fixedrange: false,
            title: expect.objectContaining({ text: undefined, standoff: 10 }),
          }),
          legend: { y: -0.14 },
        }),
        chartData: [
          {
            type: 'scatter',
            name: 'avg(nf_bytes)',
            x: [
              '2019-11-28T16:21:00.000+01:00',
              '2019-11-28T16:22:00.000+01:00',
              '2019-11-28T16:23:00.000+01:00',
              '2019-11-28T16:24:00.000+01:00',
              '2019-11-28T16:25:00.000+01:00',
            ],
            y: [24558.239393939395, 3660.5666666666666, 49989.69, 2475.225, 10034.822222222223],
            fill: 'tozeroy',
            line: { shape: 'linear', smoothing: 0.5, width: 1 },
            originalName: 'avg(nf_bytes)',
            fullPath: 'avg(nf_bytes)',
            yaxis: 'y',
          },
          {
            type: 'scatter',
            name: 'sum(nf_pkts)',
            x: [
              '2019-11-28T16:21:00.000+01:00',
              '2019-11-28T16:22:00.000+01:00',
              '2019-11-28T16:23:00.000+01:00',
              '2019-11-28T16:24:00.000+01:00',
              '2019-11-28T16:25:00.000+01:00',
            ],
            y: [14967, 1239, 20776, 1285, 4377],
            fill: 'tozeroy',
            line: { shape: 'linear', smoothing: 0.5, width: 1 },
            originalName: 'sum(nf_pkts)',
            fullPath: 'sum(nf_pkts)',
            yaxis: 'y',
          },
        ],
      }),
      {},
    );
  });

  describe('unsorted value groupings', () => {
    const portRow = (port: string, count: number) => ({
      key: [port],
      values: [{ key: ['count()'], value: count, rollup: true, source: 'row-leaf' as const }],
      source: 'leaf' as const,
    });
    const data = { chart: [portRow('3389', 1050), portRow('22', 6), portRow('445', 4)] };

    const renderGroupedBy = (fieldType: FieldType) =>
      render(
        <TestStoreProvider>
          <SimpleFieldTypesContextProvider fields={[new FieldTypeMapping('dst_port', fieldType)]}>
            <OriginalAreaVisualization
              config={AggregationWidgetConfig.builder()
                .visualization('area')
                .rowPivots([Pivot.createValues(['dst_port'])])
                .series([Series.forFunction('count()')])
                .build()}
              data={data}
              effectiveTimerange={effectiveTimerange}
              setLoadingState={() => {}}
              fields={Immutable.List()}
              height={1024}
              onChange={() => {}}
              toggleEdit={() => {}}
              width={800}
            />
          </SimpleFieldTypesContextProvider>
        </TestStoreProvider>,
      );

    it('shows numeric values in ascending order', () => {
      renderGroupedBy(FieldTypes.LONG());

      expect(GenericPlot).toHaveBeenCalledWith(
        expect.objectContaining({
          layout: expect.objectContaining({
            xaxis: expect.objectContaining({ type: 'category', categoryarray: ['22', '445', '3389'] }),
          }),
          chartData: [expect.objectContaining({ x: ['22', '445', '3389'], y: [6, 4, 1050] })],
        }),
        {},
      );
    });

    it('keeps the result order for text values', () => {
      renderGroupedBy(FieldTypes.STRING());

      expect(GenericPlot).toHaveBeenCalledWith(
        expect.objectContaining({
          chartData: [expect.objectContaining({ x: ['3389', '22', '445'], y: [1050, 6, 4] })],
        }),
        {},
      );
    });
  });
});
