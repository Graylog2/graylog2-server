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
import { getFormatSettingsByData } from 'views/components/visualizations/utils/chartLayoutGenerators';
import formatValueWithUnitLabel from 'views/components/visualizations/utils/formatValueWithUnitLabel';
import { getPrettifiedValue } from 'views/components/visualizations/utils/unitConverters';

export type YAxisLayout = {
  range: [number, number];
  tickvals: Array<number>;
  ticktext: Array<string>;
};

const GRAPH_HEIGHT = 200;
// The traffic limit legend below the graph takes about this much height, which is added to keep the plot area size.
const TRAFFIC_LIMIT_LEGEND_HEIGHT = 30;
// The y-axis range usually ends exactly at the traffic limit, which cuts off the upper half of its line.
const TRAFFIC_LIMIT_HEADROOM = 0.05;

const getBinarySizeYAxis = (values: Array<number>) => getFormatSettingsByData('binary_size', values) as YAxisLayout;

// The y-axis for the traffic and the traffic limit, with some room above the traffic limit line.
export const getYAxis = (traffic: Array<number>, trafficLimit?: number): YAxisLayout => {
  if (!trafficLimit) {
    return getBinarySizeYAxis(traffic);
  }

  const yAxis = getBinarySizeYAxis([...traffic, trafficLimit]);
  const [rangeMin, rangeMax] = yAxis.range;

  return { ...yAxis, range: [rangeMin, rangeMax * (1 + TRAFFIC_LIMIT_HEADROOM)] };
};

// The y-axis for the traffic only, to zoom in on it.
export const getZoomedYAxis = (traffic: Array<number>): YAxisLayout => getBinarySizeYAxis(traffic);

// Zooming in on the traffic only helps when it moves the traffic limit line out of view. The zoomed y-axis ends at a
// rounded-up tick, which can reach the traffic limit even when the traffic stays below it. Without traffic, the zoomed
// y-axis range would be [0, 0].
export const canZoomIn = (traffic: Array<number>, trafficLimit?: number): boolean => {
  if (!trafficLimit) {
    return false;
  }

  const [, zoomedRangeMax] = getZoomedYAxis(traffic).range;

  return zoomedRangeMax > 0 && zoomedRangeMax < trafficLimit;
};

// Includes the value, so the legend still makes sense when zoomed in, with the traffic limit line out of view.
export const getTrafficLimitLabel = (trafficLimit: number) => {
  const prettified = getPrettifiedValue(trafficLimit, { abbrev: 'b', unitType: 'binary_size' });

  return `Licensed traffic limit: ${formatValueWithUnitLabel(prettified.value, prettified.unit.abbrev)}`;
};

export const getGraphHeight = (trafficLimit?: number) =>
  trafficLimit ? GRAPH_HEIGHT + TRAFFIC_LIMIT_LEGEND_HEIGHT : GRAPH_HEIGHT;
