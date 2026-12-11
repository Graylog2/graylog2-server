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
import { getHoverTemplateSettings } from 'views/components/visualizations/utils/chartLayoutGenerators';
import FieldUnit from 'views/logic/aggregationbuilder/FieldUnit';

import { canZoomIn, getGraphHeight, getYAxis, getZoomedYAxis } from './trafficGraphLayout';

type Props = {
  traffic: { [key: string]: number };
  width: number;
  trafficLimit?: number;
};

const GraphWrapper = styled.div<{
  $width: number;
  $height: number;
}>(
  ({ $width, $height }) => css`
    height: ${$height}px;
    width: ${$width}px;
  `,
);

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

  const yAxis = useMemo(() => getYAxis(yValues, trafficLimit), [trafficLimit, yValues]);
  const zoomedYAxis = useMemo(() => getZoomedYAxis(yValues), [yValues]);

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
      yaxis: { rangemode: 'tozero', ...yAxis },
      updatemenus: [
        {
          buttons: [
            {
              args: [
                {
                  'yaxis.range': zoomedYAxis.range,
                  'yaxis.tickvals': zoomedYAxis.tickvals,
                  'yaxis.ticktext': zoomedYAxis.ticktext,
                  // Zooming in moves the traffic limit line out of view (see `canZoomIn`), so its legend entry is
                  // hidden as well.
                  showlegend: false,
                },
              ],
              args2: [
                {
                  'yaxis.range': yAxis.range,
                  'yaxis.tickvals': yAxis.tickvals,
                  'yaxis.ticktext': yAxis.ticktext,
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
          // Plotly shows the button for any value except `false`, so this needs to be a boolean.
          visible: canZoomIn(yValues, trafficLimit),
          // Directly above the plot area, so Plotly reserves exactly the height of the button for it.
          xanchor: 'right',
          yanchor: 'bottom',
          x: 1,
          y: 1,
        },
      ],
    }),
    [theme.colors.global.link, trafficLimit, yAxis, yValues, zoomedYAxis],
  );

  const trafficLayout = useMemo(() => {
    const layoutWithTrafficLimit = { ...layout, ...trafficLimitLegend, ...trafficLimitAnnotationShape };

    return trafficLimit ? layoutWithTrafficLimit : layout;
  }, [layout, trafficLimit, trafficLimitAnnotationShape]);

  return (
    <GraphWrapper $width={width} $height={getGraphHeight(trafficLimit)} role="figure" aria-label="Traffic graph">
      <GenericPlot chartData={chartData} layout={trafficLayout} />
    </GraphWrapper>
  );
};

export default TrafficGraph;
