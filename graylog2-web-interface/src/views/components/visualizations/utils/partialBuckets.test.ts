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
import { coverage, hoverPeriod, partialBucketLabel, toBucket, wallClockWidth } from './partialBuckets';

const ms = (iso: string) => new Date(iso).getTime();
const HOUR = 3_600_000;

describe('partialBuckets', () => {
  describe('coverage', () => {
    const start = ms('2026-12-09T20:20:00.000Z');
    const end = ms('2026-12-09T20:30:00.000Z');

    it('is 0 for a bucket outside the range', () => {
      expect(coverage(start, end, ms('2026-12-09T21:00:00.000Z'), ms('2026-12-09T22:00:00.000Z'))).toBe(0);
    });
  });

  describe('toBucket', () => {
    it('keeps fixed intervals constant on the wall clock when the clock springs forward', () => {
      const bucket = toBucket(
        '2026-03-29T00:00:00.000+01:00',
        { quantity: 12, unit: 'h' },
        'Europe/Berlin',
        0,
        Infinity,
      );

      expect(bucket.end.format()).toBe('2026-03-29T12:00:00+02:00');
      expect(bucket.end.valueOf() - bucket.start.valueOf()).toBe(11 * HOUR);
      expect(wallClockWidth(bucket)).toBe(12 * HOUR);
    });

    it('never gets a negative width when the clock falls back', () => {
      const bucket = toBucket(
        '2026-10-25T02:50:00.000+02:00',
        { quantity: 10, unit: 'm' },
        'Europe/Berlin',
        0,
        Infinity,
      );

      expect(bucket.end.format()).toBe('2026-10-25T03:00:00+01:00');
      expect(wallClockWidth(bucket)).toBe(10 * 60_000);
    });
  });

  describe('bucketing and display time zones', () => {
    it('computes buckets in the bucketing time zone and draws them in the display time zone', () => {
      const bucket = toBucket(
        '2026-02-28T19:00:00.000-05:00',
        { quantity: 1, unit: 'M', timezone: 'UTC' },
        'America/New_York',
        0,
        Infinity,
      );

      expect(bucket.end.toISOString()).toBe('2026-04-01T00:00:00.000Z');
      expect(bucket.end.format()).toBe('2026-03-31T20:00:00-04:00');
      expect(wallClockWidth(bucket)).toBe(31 * 24 * HOUR + HOUR);
    });
  });

  describe('wallClockWidth', () => {
    it('uses the elapsed time when the display time zone falls back within the bucket', () => {
      const interval = { quantity: 1, unit: 'h', timezone: 'UTC' };
      const bucket = toBucket('2026-10-25T02:00:00.000+02:00', interval, 'Europe/Berlin', 0, Infinity);

      expect(wallClockWidth(bucket)).toBe(HOUR);
    });
  });

  describe('hoverPeriod', () => {
    it('starts at the first bucket when bucketing and display time zone are equal', () => {
      const start = ms('2026-12-09T20:20:00.000Z');
      const period = hoverPeriod(start, { quantity: 1, unit: 'h', timezone: 'UTC' }, 'UTC');

      expect(period).toMatchObject({ xperiod: HOUR, xperiod0: '2026-12-09T20:20:00.000Z' });
      expect(period.middle(start + 2 * HOUR)).toBe(start + 2.5 * HOUR);
    });

    it('keeps days apart when the display time zone falls back', () => {
      const period = hoverPeriod(
        ms('2026-10-24T02:00:00.000Z'),
        { quantity: 1, unit: 'd', timezone: 'UTC' },
        'Europe/Berlin',
      );

      expect(period.middle(ms('2026-10-25T02:00:00.000Z'))).toBe(ms('2026-10-25T13:00:00.000Z'));
      expect(period.middle(ms('2026-10-26T01:00:00.000Z'))).toBe(ms('2026-10-26T13:00:00.000Z'));
    });

    it('keeps months apart when buckets start at the end of the previous month', () => {
      const period = hoverPeriod(
        ms('2026-09-30T20:00:00.000Z'),
        { quantity: 1, unit: 'M', timezone: 'UTC' },
        'America/New_York',
      );

      expect(period.xperiod).toBe('M1');
      expect(period.middle(ms('2026-10-31T20:00:00.000Z'))).toBe(ms('2026-11-15T19:00:00.000Z'));
      expect(period.middle(ms('2026-11-30T19:00:00.000Z'))).toBe(ms('2026-12-16T07:00:00.000Z'));
    });
  });

  describe('partialBucketLabel', () => {
    it('is empty when the missing part is too small to show', () => {
      const interval = { quantity: 30, unit: 'm' };
      const bucket = toBucket('2026-12-09T23:30:00.000Z', interval, 'UTC', 0, ms('2026-12-09T23:59:59.000Z'));

      expect(partialBucketLabel(bucket, interval)).toBe('');
    });

    it('describes calendar months in days', () => {
      const bucket = toBucket(
        '2026-12-01T00:00:00.000Z',
        { quantity: 1, unit: 'M' },
        'UTC',
        ms('2026-12-10T00:00:00.000Z'),
        Infinity,
      );

      expect(partialBucketLabel(bucket, { quantity: 1, unit: 'M' })).toBe('Partial bucket: 22 of 31 d in range');
    });
  });
});
