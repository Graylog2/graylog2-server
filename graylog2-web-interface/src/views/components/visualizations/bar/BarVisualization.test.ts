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
import AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import Pivot, { DateType, ValuesType } from 'views/logic/aggregationbuilder/Pivot';

import { alignBarsToTimeBuckets, defineSingleDateBarWidth } from './BarVisualization';

const timeRangeFrom = '2026-05-12T14:00:00.000Z';
const timeRangeTo = '2026-05-12T15:00:00.000Z';

const timePivot = Pivot.create(['timestamp'], DateType, { interval: { type: 'auto', scaling: 1 } });
const timePivotConfig = AggregationWidgetConfig.builder().rowPivots([timePivot]).build();

const bar = (name: string, x: string[]) => ({
  type: 'bar',
  name,
  originalName: name,
  x,
  y: x.map(() => 1),
});

describe('defineSingleDateBarWidth', () => {
  it('returns chart data unchanged when there is no time row pivot', () => {
    const config = AggregationWidgetConfig.builder()
      .rowPivots([Pivot.create(['action'], ValuesType, { limit: 15, skip_empty_values: false })])
      .build();
    const chartDataResult = [bar('a', ['2026-05-12T14:30:00.000Z'])];

    expect(defineSingleDateBarWidth(chartDataResult, config, timeRangeFrom, timeRangeTo)).toEqual(chartDataResult);
  });

  it('widens bars when the entire chart has only a single timestamp', () => {
    const chartDataResult = [bar('a', ['2026-05-12T14:30:00.000Z']), bar('b', ['2026-05-12T14:30:00.000Z'])];

    const result = defineSingleDateBarWidth(chartDataResult, timePivotConfig, timeRangeFrom, timeRangeTo);

    expect(result[0]).toHaveProperty('width');
    expect(result[1]).toHaveProperty('width');
  });

  it('does not widen bars in a stacked chart where only some series have a single timestamp', () => {
    const chartDataResult = [
      bar('multi-a', ['2026-05-12T14:15:00.000Z', '2026-05-12T14:30:00.000Z']),
      bar('multi-b', ['2026-05-12T14:15:00.000Z', '2026-05-12T14:30:00.000Z']),
      bar('single-a', ['2026-05-12T14:30:00.000Z']),
      bar('single-b', ['2026-05-12T14:30:00.000Z']),
    ];

    const result = defineSingleDateBarWidth(chartDataResult, timePivotConfig, timeRangeFrom, timeRangeTo);

    result.forEach((data) => {
      expect(data).not.toHaveProperty('width');
    });
  });

  it('ignores non-bar traces when deciding whether the chart spans a single timestamp', () => {
    const scatter = {
      type: 'scatter',
      name: 'Alerts',
      originalName: 'Alerts',
      x: ['2026-05-12T14:36:00.000Z'],
      y: [0],
    };
    const chartDataResult = [bar('a', ['2026-05-12T14:30:00.000Z']), bar('b', ['2026-05-12T14:30:00.000Z']), scatter];

    const result = defineSingleDateBarWidth(chartDataResult, timePivotConfig, timeRangeFrom, timeRangeTo);

    expect(result[0]).toHaveProperty('width');
    expect(result[1]).toHaveProperty('width');
    expect(result[2]).not.toHaveProperty('width');
  });
});

describe('alignBarsToTimeBuckets', () => {
  const TEN_MINUTES = 600_000;
  const interval = { quantity: 10, unit: 'm' };
  const from = '2026-12-09T20:24:00.000Z';
  const to = '2026-12-09T20:43:00.000Z';
  const keys = ['2026-12-09T20:20:00.000Z', '2026-12-09T20:30:00.000Z', '2026-12-09T20:40:00.000Z'];
  const align = (traces: Array<ReturnType<typeof bar>>, barmode?: 'group' | 'stack', opacity?: number) =>
    alignBarsToTimeBuckets(
      traces.map((trace) => ({ ...trace, ...(opacity === undefined ? {} : { opacity }) })),
      { interval, timezone: 'UTC', from, to, barmode },
    );

  it('fades partial buckets by their coverage and labels them', () => {
    const { chartData } = align([bar('a', keys)], undefined, 0.8);

    expect(chartData[0]).not.toHaveProperty('opacity');
    expect(chartData[0].marker.opacity[0]).toBeCloseTo(0.48);
    expect(chartData[0].marker.opacity[1]).toBeCloseTo(0.8);
    expect(chartData[0].marker.opacity[2]).toBeCloseTo(0.8 * 0.3);
    expect(chartData[0].hovertext).toEqual([
      'Partial bucket: 6 of 10 min in range',
      '',
      'Partial bucket: 3 of 10 min in range',
    ]);
  });

  it('keeps barely covered buckets visible', () => {
    const { chartData } = alignBarsToTimeBuckets([bar('a', keys)], {
      interval,
      timezone: 'UTC',
      from: '2026-12-09T20:29:30.000Z',
      to,
      barmode: undefined,
    });

    expect(chartData[0].marker.opacity[0]).toBe(0.25);
  });

  it('splits buckets between grouped traces', () => {
    const { chartData } = align([bar('a', keys), bar('b', keys)], 'group');

    expect(chartData[0].width).toEqual([TEN_MINUTES / 2, TEN_MINUTES / 2, TEN_MINUTES / 2]);
    expect(chartData[0].offset).toEqual([-TEN_MINUTES / 2, -TEN_MINUTES / 2, -TEN_MINUTES / 2]);
    expect(chartData[1].offset).toEqual([0, 0, 0]);
  });

  it('keeps stacked traces on the full bucket', () => {
    const { chartData } = align([bar('a', keys), bar('b', keys)], 'stack');

    expect(chartData[1].width).toEqual([TEN_MINUTES, TEN_MINUTES, TEN_MINUTES]);
    expect(chartData[1].offset).toEqual([-TEN_MINUTES / 2, -TEN_MINUTES / 2, -TEN_MINUTES / 2]);
  });

  it('adds the partial bucket line to custom hover templates', () => {
    const { chartData } = alignBarsToTimeBuckets(
      [{ ...bar('a', keys), hovertemplate: '%{text}<br><extra>%{meta}</extra>' }],
      { interval, timezone: 'UTC', from, to, barmode: undefined },
    );

    expect(chartData[0].hovertemplate).toBe('%{text}<br>%{hovertext}<extra>%{meta}</extra>');
  });

  it('splits buckets between preset offset groups of stacked traces', () => {
    const { chartData } = alignBarsToTimeBuckets(
      [
        { ...bar('count', keys), offsetgroup: 'y', yaxis: 'y' },
        { ...bar('avg', keys), offsetgroup: 'y', yaxis: 'y' },
        { ...bar('bytes', keys), offsetgroup: 'y2', yaxis: 'y2' },
      ],
      { interval, timezone: 'UTC', from, to, barmode: 'stack' },
    );

    expect(chartData.map((trace) => trace.width[0])).toEqual([TEN_MINUTES / 2, TEN_MINUTES / 2, TEN_MINUTES / 2]);
    expect(chartData.map((trace) => trace.offset[0])).toEqual([-TEN_MINUTES / 2, -TEN_MINUTES / 2, 0]);
  });

  it('does not fade buckets for all messages', () => {
    const { chartData, timerange } = alignBarsToTimeBuckets([bar('a', keys)], {
      interval: { ...interval, all_messages: true },
      timezone: 'UTC',
      from,
      to,
      barmode: undefined,
    });

    expect(chartData[0].marker.opacity).toEqual([1, 1, 1]);
    expect(chartData[0].hovertext).toEqual(['', '', '']);
    expect(timerange).toEqual({ from: '2026-12-09T20:20:00.000+00:00', to: '2026-12-09T20:50:00.000+00:00' });
  });

  it('uses the same hover period for traces with different first buckets', () => {
    const { chartData } = align([bar('a', keys.slice(1)), bar('b', keys)], 'stack');

    expect(chartData.map(({ xperiod, xperiod0, xperiodalignment }) => [xperiod, xperiod0, xperiodalignment])).toEqual([
      [TEN_MINUTES, keys[0], 'middle'],
      [TEN_MINUTES, keys[0], 'middle'],
    ]);
  });

  it('widens a single narrow bucket around its middle', () => {
    const { chartData } = alignBarsToTimeBuckets([bar('a', [keys[1]]), bar('b', [keys[1]])], {
      interval,
      timezone: 'UTC',
      from: '2026-12-05T00:00:00.000Z',
      to: '2026-12-15T00:00:00.000Z',
      barmode: 'group',
    });
    const width = 10 * 24 * 6 * TEN_MINUTES * 0.03;

    expect(chartData[0]).toMatchObject({ xperiod: width, width: [width / 2], offset: [-width / 2] });
    expect(chartData[1]).toMatchObject({ xperiod: width, width: [width / 2], offset: [0] });
  });

  it('handles bar traces without buckets', () => {
    expect(align([bar('a', [])]).timerange).toEqual({ from, to });
  });

  it('leaves the event overlay alone', () => {
    const events = { type: 'scatter', name: 'Alerts', originalName: 'Alerts', x: [keys[1]], y: [0] };
    const { chartData } = alignBarsToTimeBuckets([bar('a', keys), events], {
      interval,
      timezone: 'UTC',
      from,
      to,
      barmode: undefined,
    });

    expect(chartData[1]).toBe(events);
  });
});
