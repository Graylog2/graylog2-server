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
import { render, screen, waitFor, within } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import PlotLegend from 'views/components/visualizations/PlotLegend';
import ColorMapper from 'views/components/visualizations/ColorMapper';
import AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import Pivot from 'views/logic/aggregationbuilder/Pivot';
import WidgetFocusContext from 'views/components/contexts/WidgetFocusContext';
import Series from 'views/logic/aggregationbuilder/Series';
import { keySeparator } from 'views/Constants';
import useExternalValueActions from 'views/hooks/useExternalValueActions';
import TestStoreProvider from 'views/test/TestStoreProvider';
import useViewsPlugin from 'views/test/testViewsPlugin';
import asMock from 'helpers/mocking/AsMock';

import ChartColorContext from './ChartColorContext';

jest.mock('views/logic/queries/useCurrentQueryId', () => () => 'active-query-id');
jest.mock('views/hooks/useExternalValueActions');

const colors = ColorMapper.create();
const setColor = jest.fn();
const chartData = [{ name: 'name1' }, { name: 'name2' }, { name: 'name3' }];
const columnPivots = [Pivot.create(['field1'], 'unknown')];
const config = AggregationWidgetConfig.builder()
  .series([Series.forFunction('count')])
  .columnPivots(columnPivots)
  .build();

const SUT = ({
  chartDataProp = chartData,
  plotConfig = config,
  neverHide = false,
}: {
  chartDataProp?: Array<{ name: string }>;
  plotConfig?: AggregationWidgetConfig;
  neverHide?: boolean;
}) => (
  <TestStoreProvider>
    <WidgetFocusContext.Provider
      value={{
        focusedWidget: undefined,
        setWidgetFocusing: jest.fn(),
        unsetWidgetFocusing: jest.fn(),
        unsetWidgetEditing: jest.fn(),
        setWidgetEditing: jest.fn(),
      }}>
      <ChartColorContext.Provider value={{ colors, setColor }}>
        <PlotLegend config={plotConfig} chartData={chartDataProp} height={480} width={640} neverHide={neverHide}>
          <div>Plot</div>
        </PlotLegend>
      </ChartColorContext.Provider>
    </WidgetFocusContext.Provider>
  </TestStoreProvider>
);

describe('PlotLegend', () => {
  useViewsPlugin();

  beforeEach(() => {
    asMock(useExternalValueActions).mockReturnValue({
      isLoading: false,
      externalValueActions: [],
      isError: false,
    });
  });

  it('should render the plot legend', async () => {
    render(<SUT />);
    await screen.findByText('name1');
    await screen.findByText('name2');
    await screen.findByText('name3');
  });

  it('should render the color hint', async () => {
    render(<SUT />);
    await screen.findAllByLabelText('Color Hint');
  });

  it('should set a color when clicking on the color hint', async () => {
    render(<SUT />);
    const colorHints = await screen.findAllByLabelText('Color Hint');
    await userEvent.click(colorHints[0]);

    await screen.findByRole('heading', { name: /Configuration for name1/i });
    const color = screen.getByTitle('#b71c1c');
    await userEvent.click(color);

    await waitFor(() => expect(setColor).toHaveBeenCalledWith('name1', '#b71c1c'));
  });

  it('should open the value context menu', async () => {
    render(<SUT />);

    const value = await screen.findByText('name1');
    await userEvent.click(value);

    await screen.findByText('Actions');
  });

  it('anchors a long value’s action menu to the element that truncates it', async () => {
    const host = 'fw-edge-frankfurt-02.corp.example.net';
    render(<SUT chartDataProp={[{ name: host }]} />);

    const trigger = await screen.findByText(host);

    expect(trigger).toHaveAttribute('aria-haspopup', 'menu');
    expect(trigger).toHaveStyle({ overflow: 'hidden', textOverflow: 'ellipsis' });

    await userEvent.click(trigger);

    expect(trigger).toHaveAttribute('aria-expanded', 'true');
    await within(await screen.findByRole('menu')).findByText('Actions');
  });

  it('keeps both value action menus reachable in a grouped legend entry', async () => {
    const host = 'fw-edge-frankfurt-02.corp.example.net';
    const port = '8443';
    const plotConfig = config
      .toBuilder()
      .columnPivots([Pivot.create(['src_host', 'dst_port'], 'unknown')])
      .build();
    render(<SUT chartDataProp={[{ name: `${host}${keySeparator}${port}` }]} plotConfig={plotConfig} />);

    const hostTrigger = await screen.findByText(host);
    const portTrigger = await screen.findByText(port);

    expect(hostTrigger).toHaveStyle({ flex: '1 1 0px', minWidth: '0', textOverflow: 'ellipsis' });
    expect(portTrigger).toHaveStyle({ flex: '1 1 0px', minWidth: '0', textOverflow: 'ellipsis' });

    await userEvent.click(hostTrigger);
    await within(await screen.findByRole('menu')).findByText(/src_host =/);
    await userEvent.click(portTrigger);
    await within(await screen.findByRole('menu')).findByText(/dst_port =/);
  });

  it('should render with a lot of values', async () => {
    const charDataProp = [1, 2, 3, 4, 5, 6, 7, 8, 10, 11].map((i) => ({ name: `name${i}` }));
    render(<SUT chartDataProp={charDataProp} />);
    await screen.findByText('name1');
    await screen.findByText('name11');
  });

  it('should hide with a single value', async () => {
    const plotConfig = AggregationWidgetConfig.builder()
      .series([Series.forFunction('count')])
      .build();
    render(<SUT chartDataProp={[{ name: 'name1' }]} plotConfig={plotConfig} />);

    expect(screen.queryByText('name1')).not.toBeInTheDocument();
  });

  it('should not add value action menu for series', async () => {
    render(<SUT chartDataProp={[{ name: `name1${keySeparator}count` }]} />);

    const value = await screen.findByText('count');
    await userEvent.click(value);

    expect(screen.queryByText('Actions')).not.toBeInTheDocument();
  });

  it('should not hide with a single value if configured', async () => {
    const plotConfig = AggregationWidgetConfig.builder()
      .series([Series.forFunction('count')])
      .build();
    render(<SUT chartDataProp={[{ name: 'name1' }]} plotConfig={plotConfig} neverHide />);

    await screen.findByText('name1');
  });
});
