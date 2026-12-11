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
import { render, screen } from 'wrappedTestingLibrary';

import asMock from 'helpers/mocking/AsMock';
import mockComponent from 'helpers/mocking/MockComponent';
import GenericPlot from 'views/components/visualizations/GenericPlot';

import TrafficGraph from './TrafficGraph';

// Plotly does not render in jsdom, so these tests check the layout passed to the plot.
// The calculations behind it are tested in trafficGraphLayout.test.ts.
jest.mock('views/components/visualizations/GenericPlot', () => jest.fn(mockComponent('GenericPlot')));

const sampleTraffic = {
  '2026-04-07T00:00:00.000Z': 1024,
  '2026-04-08T00:00:00.000Z': 2048,
  '2026-04-09T00:00:00.000Z': 4096,
};

const lastLayout = () => asMock(GenericPlot).mock.lastCall[0].layout;

describe('TrafficGraph', () => {
  it('configures xaxis with tickformat and hoverformat to prevent millisecond display', () => {
    render(<TrafficGraph traffic={sampleTraffic} width={600} />);

    expect(lastLayout().xaxis).toMatchObject({
      type: 'date',
      tickformat: '%b %d',
      hoverformat: '%b %d, %Y',
    });
  });

  it('sets xaxis title to Date (UTC)', () => {
    render(<TrafficGraph traffic={sampleTraffic} width={600} />);

    expect(lastLayout().xaxis.title).toEqual({ text: 'Date (UTC)' });
  });

  it('explains the traffic limit line in a legend instead of a label next to it', () => {
    const trafficLimit = 8192;

    render(<TrafficGraph traffic={sampleTraffic} width={600} trafficLimit={trafficLimit} />);

    const { chartData, layout } = asMock(GenericPlot).mock.lastCall[0];

    expect(layout.showlegend).toBe(true);
    expect(layout.annotations).toBeUndefined();
    expect(layout.shapes).toEqual([
      expect.objectContaining({ name: 'Licensed traffic limit', showlegend: true, y0: trafficLimit, y1: trafficLimit }),
    ]);
    expect(chartData).toEqual([expect.objectContaining({ type: 'bar', showlegend: false })]);
  });

  it('does not show a legend without a traffic limit', () => {
    render(<TrafficGraph traffic={sampleTraffic} width={600} />);

    expect(lastLayout().showlegend).toBe(false);
    expect(lastLayout().shapes).toBeUndefined();
  });

  it('makes the graph taller with a traffic limit, to make room for the legend', () => {
    const { rerender } = render(<TrafficGraph traffic={sampleTraffic} width={600} />);

    expect(screen.getByRole('figure', { name: 'Traffic graph' })).toHaveStyleRule('height', '200px');

    rerender(<TrafficGraph traffic={sampleTraffic} width={600} trafficLimit={8192} />);

    expect(screen.getByRole('figure', { name: 'Traffic graph' })).toHaveStyleRule('height', '230px');
  });

  it('shows the Zoom/Reset button when the traffic stays below the traffic limit', () => {
    render(<TrafficGraph traffic={sampleTraffic} width={600} trafficLimit={8192} />);

    expect(lastLayout().updatemenus[0].visible).toBe(true);
  });

  it('hides the Zoom/Reset button without a traffic limit', () => {
    render(<TrafficGraph traffic={sampleTraffic} width={600} />);

    expect(lastLayout().updatemenus[0].visible).toBe(false);
  });

  it('switches between the y-axis with and without the traffic limit when zooming', () => {
    render(<TrafficGraph traffic={sampleTraffic} width={600} trafficLimit={8192} />);

    const layout = lastLayout();
    const [zoomButton] = layout.updatemenus[0].buttons;

    expect(zoomButton.args[0]['yaxis.range']).toEqual([0, 4096]);
    expect(zoomButton.args2[0]['yaxis.range']).toEqual(layout.yaxis.range);
  });

  it('hides the traffic limit legend while zoomed in on the traffic', () => {
    render(<TrafficGraph traffic={sampleTraffic} width={600} trafficLimit={8192} />);

    const [zoomButton] = lastLayout().updatemenus[0].buttons;

    expect(zoomButton.args[0]).toEqual(expect.objectContaining({ showlegend: false }));
    expect(zoomButton.args2[0]).toEqual(expect.objectContaining({ showlegend: true }));
  });
});
