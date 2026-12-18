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
import { NO_TIMERANGE_OVERRIDE, RELATIVE_ALL_TIME } from 'views/Constants';
import { normalizeIfClassifiedRelativeTimeRange } from 'views/components/time-range-picker/RelativeTimeRangeClassifiedHelper';
import { isTypeKeyword } from 'views/typeGuards/timeRange';
import type { TimeRangePickerTimeRange } from 'views/components/time-range-picker/types';

import type { TimeRange, NoTimeRangeOverride } from './Query';

// Moved to `logic/timerange/normalizeTimeRangeForBackend`, which pages outside of the search can use, too.
export { default as normalizeFromSearchBarForBackend } from 'logic/timerange/normalizeTimeRangeForBackend';

export const normalizeIfAllMessagesRange = (timeRange: TimeRange | NoTimeRangeOverride | undefined) => {
  if ('type' in timeRange && isAllMessagesRange(timeRange)) {
    return {
      type: timeRange.type,
      range: RELATIVE_ALL_TIME,
    };
  }

  return timeRange;
};

export const normalizeFromPickerForSearchBar = (timeRange: TimeRangePickerTimeRange | undefined) => {
  if (!timeRange) {
    return NO_TIMERANGE_OVERRIDE;
  }

  const normalizeIfKeywordTimeRange = (tr: TimeRange | NoTimeRangeOverride) => {
    if (isTypeKeyword(tr)) {
      return {
        type: tr.type,
        timezone: tr.timezone,
        keyword: tr.keyword,
      };
    }

    return tr;
  };

  return normalizeIfKeywordTimeRange(normalizeIfAllMessagesRange(normalizeIfClassifiedRelativeTimeRange(timeRange)));
};
