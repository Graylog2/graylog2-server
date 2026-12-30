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
import type { Moment } from 'moment';

import type { RowTimeInterval } from 'views/logic/searchtypes/pivot/PivotHandler';
import { DATE_TIME_FORMATS, addOnWallClock, toDateObject, wallClockMillis } from 'util/DateTime';

export type Bucket = {
  start: Moment;
  end: Moment;
  coverage: number;
};

export type HoverPeriod = {
  xperiod: number | string;
  xperiod0: string;
  middle: (start: number) => number;
};

const FIXED_UNIT_MS: Record<string, number> = {
  ms: 1,
  s: 1_000,
  m: 60_000,
  h: 3_600_000,
  d: 86_400_000,
  w: 604_800_000,
};

const HOUR_MS = FIXED_UNIT_MS.h;
const DAY_MS = FIXED_UNIT_MS.d;

const UNIT_LABELS: Record<string, string> = {
  ms: 'ms',
  s: 's',
  m: 'min',
  h: 'h',
};

// The search engine rounds buckets in local time, so bucket lengths are constant on the wall clock.
export const bucketEnd = (start: Moment, { quantity, unit }: RowTimeInterval): Moment => {
  const fixedUnitMs = FIXED_UNIT_MS[unit];

  return fixedUnitMs === undefined
    ? addOnWallClock(start, quantity, unit as 'M')
    : addOnWallClock(start, quantity * fixedUnitMs, 'ms');
};

export const coverage = (start: number, end: number, from: number, to: number) => {
  const length = end - start;

  if (length <= 0) {
    return 1;
  }

  return Math.min(1, Math.max(0, (Math.min(end, to) - Math.max(start, from)) / length));
};

export const toBucket = (
  key: string,
  interval: RowTimeInterval,
  displayTimezone: string,
  from: number,
  to: number,
): Bucket => {
  const bucketStart = toDateObject(key, ['internal'], interval.timezone ?? displayTimezone);
  const bucketEndTime = bucketEnd(bucketStart, interval);

  return {
    start: bucketStart.clone().tz(displayTimezone),
    end: bucketEndTime.clone().tz(displayTimezone),
    coverage: coverage(bucketStart.valueOf(), bucketEndTime.valueOf(), from, to),
  };
};

export const wallClockWidth = ({ start, end }: Bucket) => {
  const width = wallClockMillis(end) - wallClockMillis(start);

  // Not positive when the display time zone falls back within a bucket of another time zone.
  return width > 0 ? width : end.valueOf() - start.valueOf();
};

// Same month arithmetic as Plotly, to get the same periods for starts at the end of a month.
const addMonths = (time: number, months: number) => {
  const date = new Date(time + 3 * DAY_MS);

  return date.setUTCMonth(date.getUTCMonth() + months) - 3 * DAY_MS;
};

/**
 * Plotly period covering each bucket, so that hovering selects the bucket under the cursor. All times are wall-clock times.
 */
export const hoverPeriod = (
  firstStart: number,
  { quantity, unit, timezone }: RowTimeInterval,
  displayTimezone: string,
): HoverPeriod => {
  const length = FIXED_UNIT_MS[unit] === undefined ? undefined : quantity * FIXED_UNIT_MS[unit];
  // With different time zones, a clock change can move later starts back by an hour.
  const mayShift = (timezone ?? displayTimezone) !== displayTimezone && (length === undefined || length > HOUR_MS);
  const anchor = mayShift ? firstStart - HOUR_MS : firstStart;
  const boundary = (idx: number) => (length ? anchor + idx * length : addMonths(anchor, idx * quantity));

  return {
    xperiod: length ?? `M${quantity}`,
    xperiod0: new Date(anchor).toISOString(),
    middle: (start: number) => {
      let idx = length ? Math.floor((start - anchor) / length) : 0;

      while (boundary(idx + 1) <= start) {
        idx += 1;
      }

      return (boundary(idx) + boundary(idx + 1)) / 2;
    },
  };
};

/**
 * Plotly period of the given width, centered on a single bucket.
 */
export const centeredPeriod = (bucket: Bucket, width: number): HoverPeriod => {
  const middle = wallClockMillis(bucket.start) + wallClockWidth(bucket) / 2;

  return { xperiod: width, xperiod0: new Date(middle - width / 2).toISOString(), middle: () => middle };
};

export const formatBucketTime = (time: Moment) => time.format(DATE_TIME_FORMATS.internal);

const formatAmount = (value: number) => String(Number(value.toFixed(1)));

export const partialBucketLabel = ({ start, end, coverage: share }: Bucket, interval: RowTimeInterval) => {
  const unitLabel = UNIT_LABELS[interval.unit];
  const [total, label] = unitLabel
    ? [interval.quantity, unitLabel]
    : [Math.round((end.valueOf() - start.valueOf()) / DAY_MS), 'd'];

  const amount = formatAmount(share * total);

  if (amount === formatAmount(total)) {
    return '';
  }

  return `Partial bucket: ${amount} of ${total} ${label} in range`;
};
