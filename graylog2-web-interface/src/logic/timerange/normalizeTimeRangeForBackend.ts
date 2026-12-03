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
 */ import { isTypeRelativeWithEnd, isTypeRelativeWithStartOnly, isTimeRange } from 'logic/timerange/typeGuards';
import type { TimeRange, NoTimeRangeOverride } from 'logic/timerange/types';
import { adjustFormat, toUTCFromTz } from 'util/DateTime';

// Absolute time ranges from the time range picker are in the user's time zone, the backend expects ISO 8601 in UTC.
// Date times with an offset, e.g. from zooming into a chart, keep their point in time.
const normalizeTimeRangeForBackend = (
  timerange: TimeRange | NoTimeRangeOverride,
  userTz: string,
  absoluteTimeFormat: 'internal' | 'internalIndexer' = 'internal',
): TimeRange | undefined => {
  if (!isTimeRange(timerange)) {
    return undefined;
  }

  const { type } = timerange;
  switch (type) {
    case 'absolute':
      return {
        type,
        from: adjustFormat(toUTCFromTz(timerange.from, userTz), absoluteTimeFormat),
        to: adjustFormat(toUTCFromTz(timerange.to, userTz), absoluteTimeFormat),
      };
    case 'relative':
      if (isTypeRelativeWithStartOnly(timerange)) {
        return {
          type,
          range: timerange.range,
        };
      }

      if (isTypeRelativeWithEnd(timerange)) {
        if ('to' in timerange) {
          return {
            type,
            from: timerange.from,
            to: timerange.to,
          };
        }

        return {
          type,
          from: timerange.from,
        };
      }

      throw new Error('Invalid relative time range');
    case 'keyword':
      return timerange;
    default:
      throw new Error(`Invalid time range type: ${type}`);
  }
};

export default normalizeTimeRangeForBackend;
