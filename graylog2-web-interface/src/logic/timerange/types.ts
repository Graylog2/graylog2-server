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
import type { NO_TIMERANGE_OVERRIDE } from 'logic/timerange/constants';

export type TimeRangeTypes = 'relative' | 'absolute' | 'keyword';

export type RelativeTimeRangeStartOnly = {
  type: 'relative';
  range: number;
};

export type RelativeTimeRangeWithEnd = {
  type: 'relative';
  from: number;
  to?: number;
};

export type RelativeTimeRange = RelativeTimeRangeStartOnly | RelativeTimeRangeWithEnd;

export type AbsoluteTimeRange = {
  type: 'absolute';
  from: string;
  to: string;
};

export type KeywordTimeRange = {
  type: 'keyword';
  keyword: string;
  from?: string;
  to?: string;
  timezone?: string;
};

export type TimeRange = RelativeTimeRange | AbsoluteTimeRange | KeywordTimeRange;

export type NoTimeRangeOverride = typeof NO_TIMERANGE_OVERRIDE;
