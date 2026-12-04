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
import { NO_TIMERANGE_OVERRIDE } from 'logic/timerange/constants';

import normalizeTimeRangeForBackend from './normalizeTimeRangeForBackend';

describe('normalizeTimeRangeForBackend', () => {
  it('converts an absolute time range in the user time zone to ISO 8601 in UTC', () => {
    expect(
      normalizeTimeRangeForBackend(
        { type: 'absolute', from: '2026-10-01 15:56:16.660', to: '2026-10-02 15:56:16.660' },
        'Europe/Berlin',
      ),
    ).toEqual({ type: 'absolute', from: '2026-10-01T13:56:16.660+00:00', to: '2026-10-02T13:56:16.660+00:00' });
  });

  it('keeps the point in time of absolute date times with an offset', () => {
    expect(
      normalizeTimeRangeForBackend(
        { type: 'absolute', from: '2026-10-01T13:56:16.660+00:00', to: '2026-10-02T13:56:16.660+00:00' },
        'Europe/Berlin',
      ),
    ).toEqual({ type: 'absolute', from: '2026-10-01T13:56:16.660+00:00', to: '2026-10-02T13:56:16.660+00:00' });
  });

  it('uses the requested format for absolute time ranges', () => {
    expect(
      normalizeTimeRangeForBackend(
        { type: 'absolute', from: '2026-10-01 15:56:16.660', to: '2026-10-02 15:56:16.660' },
        'Europe/Berlin',
        'internalIndexer',
      ),
    ).toEqual({ type: 'absolute', from: '2026-10-01T13:56:16.660Z', to: '2026-10-02T13:56:16.660Z' });
  });

  it.each([
    { type: 'relative' as const, range: 300 },
    { type: 'relative' as const, from: 600, to: 300 },
    { type: 'relative' as const, from: 600 },
    { type: 'keyword' as const, keyword: 'last five minutes', timezone: 'Europe/Berlin' },
  ])('keeps $type time range $range$from$keyword', (timeRange) => {
    expect(normalizeTimeRangeForBackend(timeRange, 'Europe/Berlin')).toEqual(timeRange);
  });

  it('returns undefined without a time range override', () => {
    expect(normalizeTimeRangeForBackend(NO_TIMERANGE_OVERRIDE, 'Europe/Berlin')).toBeUndefined();
  });
});
