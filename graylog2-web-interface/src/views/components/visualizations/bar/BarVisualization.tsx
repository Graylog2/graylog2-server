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
import { useCallback, useMemo } from 'react';
import type { Layout } from 'plotly.js';

import type { VisualizationComponentProps } from 'views/components/aggregationbuilder/AggregationBuilder';
import { makeVisualization, retrieveChartData } from 'views/components/aggregationbuilder/AggregationBuilder';
import { DateType } from 'views/logic/aggregationbuilder/Pivot';
import BarVisualizationConfig from 'views/logic/aggregationbuilder/visualizations/BarVisualizationConfig';
import useChartData from 'views/components/visualizations/useChartData';
import useEvents from 'views/components/visualizations/useEvents';
import type { ChartConfig } from 'views/components/visualizations/GenericPlot';
import type AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import type ColorMapper from 'views/components/visualizations/ColorMapper';
import useChartLayoutSettingsWithCustomUnits from 'views/components/visualizations/hooks/useChartLayoutSettingsWithCustomUnits';
import useBarChartDataSettingsWithCustomUnits from 'views/components/visualizations/hooks/useBarChartDataSettingsWithCustomUnits';
import usePlotOnClickPopover from 'views/components/visualizations/hooks/usePlotOnClickPopover';
import barOnClickPopover from 'views/components/visualizations/bar/barOnClickPopover';
import useUserDateTime from 'hooks/useUserDateTime';
import type { BarMode } from 'views/logic/aggregationbuilder/visualizations/BarVisualizationConfig';
import type { Bucket } from 'views/components/visualizations/utils/partialBuckets';
import type { RowTimeInterval } from 'views/logic/searchtypes/pivot/PivotHandler';
import {
  formatBucketTime,
  partialBucketLabel,
  toBucket,
  wallClockWidth,
} from 'views/components/visualizations/utils/partialBuckets';
import isTimestampChart from 'views/components/visualizations/utils/isTimestampChart';
import { getBarChartTraceOffsetGroup } from 'views/components/visualizations/utils/chartLayoutGenerators';

import type { Generator } from '../ChartData';
import XYPlot from '../XYPlot';

type ChartDefinition = {
  type: string;
  name: string;
  x?: Array<string>;
  y?: Array<any>;
  z?: Array<Array<any>>;
  opacity?: number;
  originalName: string;
  unit?: string;
  yaxis?: string;
};

type BucketAlignableTrace = {
  type: string;
  x?: Array<string>;
  opacity?: number;
  offsetgroup?: string | number;
  yaxis?: string;
  hovertemplate?: string;
  marker?: object;
};

type BucketAlignedFields = {
  width: Array<number>;
  offset: Array<number>;
  hovertext: Array<string>;
  marker: { opacity: Array<number> };
};

const MIN_PARTIAL_BUCKET_OPACITY = 0.25;

const setChartColor = (chart: ChartConfig, colors: ColorMapper) => ({
  marker: { color: colors.get(chart.originalName ?? chart.name) },
});

export const defineSingleDateBarWidth = (
  chartDataResult: ChartDefinition[],
  config: AggregationWidgetConfig,
  timeRangeFrom: string,
  timeRangeTo: string,
) => {
  const barWidth = 0.03; // width in percentage, relative to chart width
  const minXUnits = 30;

  if (config.rowPivots.length !== 1 || config.rowPivots[0].type !== DateType) {
    return chartDataResult;
  }

  const distinctBarXValues = new Set(
    chartDataResult.filter((data) => data?.type === 'bar').flatMap((data) => data?.x ?? []),
  );

  if (distinctBarXValues.size !== 1) {
    return chartDataResult;
  }

  const timeRangeMS = new Date(timeRangeTo).getTime() - new Date(timeRangeFrom).getTime();
  const widthXUnits = timeRangeMS * barWidth;
  const width = Math.max(minXUnits, widthXUnits);

  return chartDataResult.map((data) => {
    if (data?.type === 'bar' && data?.x?.length === 1) {
      return { ...data, width: [width] };
    }

    return data;
  });
};

const offsetGroupKey = (trace: BucketAlignableTrace, idx: number, barmode: BarMode | undefined) =>
  trace.offsetgroup ?? getBarChartTraceOffsetGroup(barmode, trace.yaxis ?? 'y', idx) ?? idx;

export const alignBarsToTimeBuckets = <T extends BucketAlignableTrace>(
  chartDataResult: Array<T>,
  {
    interval,
    timezone,
    from,
    to,
    barmode,
  }: { interval: RowTimeInterval; timezone: string; from: string; to: string; barmode: BarMode | undefined },
) => {
  const fromMs = new Date(from).getTime();
  const toMs = new Date(to).getTime();
  const [coverageFrom, coverageTo] = interval.all_messages ? [-Infinity, Infinity] : [fromMs, toMs];
  const bars = chartDataResult.filter((data) => data?.type === 'bar');
  const groupKeys = [...new Set(bars.map((trace, idx) => offsetGroupKey(trace, idx, barmode)))];
  const bucketCache = new Map<string, Bucket>();
  const bucketFor = (key: string) => {
    if (!bucketCache.has(key)) {
      bucketCache.set(key, toBucket(key, interval, timezone, coverageFrom, coverageTo));
    }

    return bucketCache.get(key);
  };
  let rangeFrom = { ms: fromMs, value: from };
  let rangeTo = { ms: toMs, value: to };

  const chartData = chartDataResult.map((trace) => {
    if (trace?.type !== 'bar') {
      return trace as T & Partial<BucketAlignedFields>;
    }

    const groupIdx = groupKeys.indexOf(offsetGroupKey(trace, bars.indexOf(trace), barmode));
    const buckets = (trace.x ?? []).map((key) => bucketFor(key));

    buckets.forEach(({ start, end }) => {
      if (start.valueOf() < rangeFrom.ms) {
        rangeFrom = { ms: start.valueOf(), value: formatBucketTime(start) };
      }

      if (end.valueOf() > rangeTo.ms) {
        rangeTo = { ms: end.valueOf(), value: formatBucketTime(end) };
      }
    });

    const widths = buckets.map((bucket) => wallClockWidth(bucket) / groupKeys.length);
    const { opacity = 1, ...rest } = trace;

    return {
      ...rest,
      width: widths,
      offset: widths.map((width) => width * groupIdx),
      marker: {
        ...trace.marker,
        opacity: buckets.map((bucket) => opacity * Math.max(MIN_PARTIAL_BUCKET_OPACITY, bucket.coverage)),
      },
      hovertext: buckets.map((bucket) => (bucket.coverage < 1 ? partialBucketLabel(bucket, interval) : '')),
      ...(trace.hovertemplate ? { hovertemplate: trace.hovertemplate.replace('<extra>', '%{hovertext}<extra>') } : {}),
    } as T & Partial<BucketAlignedFields>;
  });

  return { chartData, timerange: { from: rangeFrom.value, to: rangeTo.value } };
};

const BarVisualization = makeVisualization(
  ({ config, data, effectiveTimerange, rowTimeInterval, height, width }: VisualizationComponentProps) => {
    const { userTimezone } = useUserDateTime();
    const visualizationConfig = (config.visualizationConfig ??
      BarVisualizationConfig.empty()) as BarVisualizationConfig;

    const barmode = useMemo(
      () => (visualizationConfig && visualizationConfig.barmode ? visualizationConfig.barmode : undefined),
      [visualizationConfig],
    );

    const getBarChartDataSettingsWithCustomUnits = useBarChartDataSettingsWithCustomUnits({
      config,
      barmode,
    });

    const _seriesGenerator: Generator = useCallback(
      ({ type, name, labels, values, originalName, total, idx, fullPath }): ChartDefinition => {
        const opacity = visualizationConfig?.opacity ?? 1.0;

        return {
          type,
          name,
          x: labels,
          y: values,
          opacity,
          originalName,
          ...getBarChartDataSettingsWithCustomUnits({
            originalName,
            name,
            fullPath,
            values,
            idx,
            total,
            xAxisItemsLength: labels.length,
          }),
        };
      },
      [visualizationConfig?.opacity, getBarChartDataSettingsWithCustomUnits],
    );

    const rows = useMemo(() => retrieveChartData(data), [data]);

    const _chartDataResult = useChartData(rows, {
      widgetConfig: config,
      chartType: 'bar',
      generator: _seriesGenerator,
    });

    const { eventChartData, shapes } = useEvents(config, data.events);

    const { chartData, displayedTimerange } = useMemo(() => {
      const chartDataResult = eventChartData ? [..._chartDataResult, eventChartData] : _chartDataResult;

      if (rowTimeInterval && effectiveTimerange && isTimestampChart(config)) {
        const aligned = alignBarsToTimeBuckets(chartDataResult, {
          interval: rowTimeInterval,
          timezone: userTimezone,
          from: effectiveTimerange.from,
          to: effectiveTimerange.to,
          barmode,
        });

        return { chartData: aligned.chartData, displayedTimerange: aligned.timerange };
      }

      return {
        chartData: defineSingleDateBarWidth(chartDataResult, config, effectiveTimerange?.from, effectiveTimerange?.to),
        displayedTimerange: effectiveTimerange,
      };
    }, [_chartDataResult, barmode, config, effectiveTimerange, eventChartData, rowTimeInterval, userTimezone]);

    const getChartLayoutSettingsWithCustomUnits = useChartLayoutSettingsWithCustomUnits({ config, chartData, barmode });

    const layout = useMemo<Partial<Layout>>(() => {
      const _layouts: Partial<Layout> = getChartLayoutSettingsWithCustomUnits();

      if (shapes) {
        _layouts.shapes = [...(_layouts.shapes ?? []), ...shapes];
      }

      if (barmode) {
        _layouts.barmode = barmode;
      }

      return _layouts;
    }, [shapes, barmode, getChartLayoutSettingsWithCustomUnits]);

    const { popover, initializeGraphDivRef, onChartClick } = usePlotOnClickPopover({ ...barOnClickPopover, config });

    return (
      <>
        <XYPlot
          config={config}
          axisType={visualizationConfig.axisType}
          chartData={chartData}
          effectiveTimerange={displayedTimerange}
          setChartColor={setChartColor}
          height={height}
          width={width}
          plotLayout={layout}
          onClickMarker={onChartClick}
          onInitialized={initializeGraphDivRef}
        />
        {popover}
      </>
    );
  },
  'bar',
);

export default BarVisualization;
