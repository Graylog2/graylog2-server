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
import isAllMessagesRange from 'views/logic/queries/IsAllMessagesRange';
import type { RelativeTimeRange, TimeRange } from 'views/logic/queries/Query';
import { RELATIVE_ALL_TIME } from 'views/Constants';

const secondsAgo = (timestamp: string, now: Date) => (now.getTime() - new Date(timestamp).getTime()) / 1000;

const toSecondsAgo = (timeRange: TimeRange, now: Date): { start: number; end: number } | undefined => {
  switch (timeRange.type) {
    case 'relative':
      return 'range' in timeRange
        ? { start: timeRange.range, end: 0 }
        : { start: timeRange.from, end: timeRange.to ?? 0 };
    case 'absolute':
      return { start: Math.ceil(secondsAgo(timeRange.from, now)), end: Math.floor(secondsAgo(timeRange.to, now)) };
    default:
      return undefined;
  }
};

const coveringTimeRange = (
  timeRanges: Array<TimeRange | null | undefined>,
  now: Date = new Date(),
): RelativeTimeRange | undefined => {
  if (timeRanges.length === 0 || timeRanges.some((timeRange) => !timeRange)) {
    return undefined;
  }

  if (timeRanges.some(isAllMessagesRange)) {
    return { type: 'relative', range: RELATIVE_ALL_TIME };
  }

  const bounds = timeRanges.map((timeRange) => toSecondsAgo(timeRange, now));

  if (bounds.some((bound) => !bound)) {
    return undefined;
  }

  const start = Math.max(...bounds.map(({ start: boundStart }) => boundStart));
  const end = Math.max(0, Math.min(...bounds.map(({ end: boundEnd }) => boundEnd)));

  if (start <= end) {
    return undefined;
  }

  return end === 0 ? { type: 'relative', range: start } : { type: 'relative', from: start, to: end };
};

export default coveringTimeRange;
