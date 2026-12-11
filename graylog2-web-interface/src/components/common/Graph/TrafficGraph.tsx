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
import React, { useMemo } from 'react';
import styled, { css, useTheme } from 'styled-components';

import type { PlotLayout } from 'views/components/visualizations/GenericPlot';
import GenericPlot from 'views/components/visualizations/GenericPlot';
import {
  getHoverTemplateSettings,
  getFormatSettingsByData,
} from 'views/components/visualizations/utils/chartLayoutGenerators';
import FieldUnit from 'views/logic/aggregationbuilder/FieldUnit';

type Props = {
  traffic: { [key: string]: number };
  width: number;
  trafficLimit?: number;
};

const GRAPH_HEIGHT = 200;
// The traffic limit legend below the graph takes about this much height, which is added to keep the plot area size.
const TRAFFIC_LIMIT_LEGEND_HEIGHT = 30;

const GraphWrapper = styled.div<{
  $width: number;
  $height: number;
}>(
  ({ $width, $height }) => css`
    height: ${$height}px;
    width: ${$width}px;
  `,
);

type GeneratedLayout = {
  range: [number, number];
  tickvals: Array<number>;
  ticktext: Array<string>;
};

// Depending on the traffic, a label next to the traffic limit line overlaps the bars or the Zoom/Reset button, or
// gets cut off at the top of the graph. A legend below the graph explains the line instead.
const trafficLimitLegend: Partial<PlotLayout> = {
  showlegend: true,
  legend: {
    // Below the x-axis title, which the default position overlaps on narrow screens.
    yref: 'container',
    y: 0,
    yanchor: 'bottom',
    x: 0.5,
    xanchor: 'center',
    itemclick: false,
    itemdoubleclick: false,
  },
};

// The y-axis range usually ends exactly at the traffic limit, which cuts off the upper half of its line.
const TRAFFIC_LIMIT_HEADROOM = 0.05;

const getMaxDailyValue = (arr: Array<number>) => arr.reduce((a, b) => Math.max(a, b), 0);

const TrafficGraph = ({ width, traffic, trafficLimit = undefined }: Props) => {
  const theme = useTheme();

  const yValues = useMemo(() => Object.values(traffic), [traffic]);

  const chartData = useMemo(
    () => [
      {
        type: 'bar',
        x: Object.keys(traffic),
        y: yValues,
        showlegend: false,
        ...getHoverTemplateSettings({
          convertedValues: yValues,
          unit: FieldUnit.fromJSON({ abbrev: 'b', unit_type: 'binary_size' }),
        }),
      },
    ],
    [traffic, yValues],
  );

  const maxDailyValue = useMemo(() => getMaxDailyValue(yValues), [yValues]);

  const trafficLimitAnnotationShape: Partial<PlotLayout> = useMemo(
    () => ({
      shapes: [
        {
          type: 'line',
          x0: 0,
          x1: 1,
          y0: trafficLimit,
          y1: trafficLimit,
          name: 'Licensed traffic limit',
          showlegend: true,
          xref: 'paper',
          yref: 'y',
          line: {
            color: theme.colors.variant.danger,
          },
        },
      ],
    }),
    [theme.colors.variant.danger, trafficLimit],
  );

  const valuesToGetFormatSettings = useMemo(
    () => (trafficLimit ? [...yValues, trafficLimit] : yValues),
    [trafficLimit, yValues],
  );

  const notZoomedLayout = useMemo<GeneratedLayout>(() => {
    const formatSettings = getFormatSettingsByData('binary_size', valuesToGetFormatSettings) as GeneratedLayout;
    const [rangeMin, rangeMax] = formatSettings.range;

    return {
      rangemode: 'tozero',
      ...formatSettings,
      range: trafficLimit ? [rangeMin, rangeMax * (1 + TRAFFIC_LIMIT_HEADROOM)] : formatSettings.range,
    };
  }, [trafficLimit, valuesToGetFormatSettings]);
  const zoomedLayout = useMemo(
    () => ({
      rangemode: 'tozero',
      ...(getFormatSettingsByData('binary_size', yValues) as GeneratedLayout),
    }),
    [yValues],
  );

  const layout: Partial<PlotLayout> = useMemo(
    () => ({
      showlegend: false,
      margin: {
        l: 60,
      },
      xaxis: {
        type: 'date',
        tickformat: '%b %d',
        hoverformat: '%b %d, %Y',
        title: {
          text: 'Date (UTC)',
        },
      },
      hovermode: 'x',
      hoverlabel: {
        namelength: -1,
      },
      yaxis: notZoomedLayout,
      updatemenus: [
        {
          buttons: [
            {
              args: [
                {
                  'yaxis.range': zoomedLayout.range,
                  'yaxis.tickvals': zoomedLayout.tickvals,
                  'yaxis.ticktext': zoomedLayout.ticktext,
                  // The traffic limit line is out of view when zoomed in, so its legend entry is hidden as well.
                  showlegend: false,
                },
              ],
              args2: [
                {
                  'yaxis.range': notZoomedLayout.range,
                  'yaxis.tickvals': notZoomedLayout.tickvals,
                  'yaxis.ticktext': notZoomedLayout.ticktext,
                  showlegend: true,
                },
              ],
              label: 'Zoom/Reset',
              method: 'relayout',
            },
          ],
          direction: 'right',
          showactive: false,
          // A border would show as a line along the top edge of the plot area, right above the bars.
          borderwidth: 0,
          font: {
            color: theme.colors.global.link,
          },
          active: 1,
          type: 'buttons',
          // Zooming in needs traffic below a traffic limit. Without traffic, the zoomed y-axis range would be [0, 0].
          // Plotly shows the button for any value except `false`, including `undefined` when there is no traffic limit.
          visible: !!trafficLimit && maxDailyValue > 0 && maxDailyValue < trafficLimit,
          // Directly above the plot area, so Plotly reserves exactly the height of the button for it.
          xanchor: 'right',
          yanchor: 'bottom',
          x: 1,
          y: 1,
        },
      ],
    }),
    [
      notZoomedLayout,
      maxDailyValue,
      theme.colors.global.link,
      trafficLimit,
      zoomedLayout.range,
      zoomedLayout.ticktext,
      zoomedLayout.tickvals,
    ],
  );

  const trafficLayout = useMemo(() => {
    const layoutWithTrafficLimit = { ...layout, ...trafficLimitLegend, ...trafficLimitAnnotationShape };

    return trafficLimit ? layoutWithTrafficLimit : layout;
  }, [layout, trafficLimit, trafficLimitAnnotationShape]);

  return (
    <GraphWrapper
      $width={width}
      $height={trafficLimit ? GRAPH_HEIGHT + TRAFFIC_LIMIT_LEGEND_HEIGHT : GRAPH_HEIGHT}
      data-testid="traffic-graph">
      <GenericPlot chartData={chartData} layout={trafficLayout} />
    </GraphWrapper>
  );
};

export default TrafficGraph;
