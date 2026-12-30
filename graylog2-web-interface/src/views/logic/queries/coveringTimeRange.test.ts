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
import coveringTimeRange from './coveringTimeRange';

const now = new Date('2026-12-17T12:00:00.000Z');

describe('coveringTimeRange', () => {
  it('returns the widest relative range', () => {
    expect(
      coveringTimeRange(
        [
          { type: 'relative', range: 300 },
          { type: 'relative', range: 86400 },
        ],
        now,
      ),
    ).toEqual({ type: 'relative', range: 86400 });
  });

  it('keeps the latest end of relative ranges with an end', () => {
    expect(
      coveringTimeRange(
        [
          { type: 'relative', from: 7200, to: 3600 },
          { type: 'relative', from: 900, to: 600 },
        ],
        now,
      ),
    ).toEqual({ type: 'relative', from: 7200, to: 600 });
  });

  it('converts absolute ranges into relative bounds', () => {
    expect(
      coveringTimeRange(
        [
          { type: 'absolute', from: '2026-12-10T12:00:00.000Z', to: '2026-12-11T12:00:00.000Z' },
          { type: 'relative', range: 300 },
        ],
        now,
      ),
    ).toEqual({ type: 'relative', range: 7 * 86400 });
  });

  it('keeps an end for absolute ranges in the past', () => {
    expect(
      coveringTimeRange([{ type: 'absolute', from: '2026-12-16T12:00:00.000Z', to: '2026-12-17T11:00:00.000Z' }], now),
    ).toEqual({ type: 'relative', from: 86400, to: 3600 });
  });

  it('ends now for absolute ranges ending in the future', () => {
    expect(
      coveringTimeRange([{ type: 'absolute', from: '2026-12-16T12:00:00.000Z', to: '2026-12-18T12:00:00.000Z' }], now),
    ).toEqual({ type: 'relative', range: 86400 });
  });

  it('returns undefined for absolute ranges entirely in the future', () => {
    expect(
      coveringTimeRange([{ type: 'absolute', from: '2026-12-18T12:00:00.000Z', to: '2026-12-19T12:00:00.000Z' }], now),
    ).toBeUndefined();
  });

  it('returns all time if any range covers all time', () => {
    expect(
      coveringTimeRange(
        [
          { type: 'relative', range: 300 },
          { type: 'relative', from: 0 },
        ],
        now,
      ),
    ).toEqual({ type: 'relative', range: 0 });
  });

  it('returns undefined for keyword ranges', () => {
    expect(
      coveringTimeRange(
        [
          { type: 'relative', range: 300 },
          { type: 'keyword', keyword: 'last week' },
        ],
        now,
      ),
    ).toBeUndefined();
  });

  it('returns undefined without ranges', () => {
    expect(coveringTimeRange([], now)).toBeUndefined();
    expect(coveringTimeRange([undefined], now)).toBeUndefined();
  });
});
