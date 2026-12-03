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
import type { TimeRangeQueryParameter } from 'logic/timerange/queryParameters';
import { timeRangeToQueryParameter, timeRangeFromQueryParameter } from 'logic/timerange/queryParameters';
import type { RelativeTimeRange, AbsoluteTimeRange, KeywordTimeRange } from 'logic/timerange/types';

describe('TimeRange', () => {
  describe('timeRangeToQueryParameter', () => {
    it('handles relative time ranges', () => {
      expect(timeRangeToQueryParameter({ type: 'relative', range: 300 })).toEqual({
        rangetype: 'relative',
        relative: '300',
      });

      expect(timeRangeToQueryParameter({ type: 'relative', from: 300 })).toEqual({
        rangetype: 'relative',
        from: '300',
      });

      expect(timeRangeToQueryParameter({ type: 'relative', from: 300, to: 150 })).toEqual({
        rangetype: 'relative',
        from: '300',
        to: '150',
      });

      expect(() => timeRangeToQueryParameter({ type: 'relative' } as RelativeTimeRange)).toThrow(
        /Unexpected time range/,
      );
    });

    it('handles absolute time ranges', () => {
      expect(
        timeRangeToQueryParameter({
          type: 'absolute',
          from: '2022-08-03T11:52:00+01:00',
          to: '2022-08-04T11:52:00+01:00',
        }),
      ).toEqual({ rangetype: 'absolute', from: '2022-08-03T11:52:00+01:00', to: '2022-08-04T11:52:00+01:00' });

      expect(timeRangeToQueryParameter({ type: 'absolute' } as AbsoluteTimeRange)).toEqual({
        rangetype: 'absolute',
        from: undefined,
        to: undefined,
      });
    });

    it('handles keyword time ranges', () => {
      expect(timeRangeToQueryParameter({ type: 'keyword', keyword: 'yesterday' })).toEqual({
        rangetype: 'keyword',
        keyword: 'yesterday',
      });

      expect(timeRangeToQueryParameter({ type: 'keyword' } as KeywordTimeRange)).toEqual({
        rangetype: 'keyword',
        keyword: undefined,
      });
    });

    it('includes timezone of keyword time ranges only if present', () => {
      expect(timeRangeToQueryParameter({ type: 'keyword', keyword: 'today', timezone: 'America/New_York' })).toEqual({
        rangetype: 'keyword',
        keyword: 'today',
        timezone: 'America/New_York',
      });

      expect(timeRangeToQueryParameter({ type: 'keyword', keyword: 'today' })).not.toHaveProperty('timezone');
    });
  });

  describe('timeRangeFromQueryParameter', () => {
    it('handles relative time ranges', () => {
      expect(timeRangeFromQueryParameter({ rangetype: 'relative', relative: '300' })).toEqual({
        type: 'relative',
        range: 300,
      });

      expect(timeRangeFromQueryParameter({ rangetype: 'relative', from: '300' })).toEqual({
        type: 'relative',
        from: 300,
      });

      expect(timeRangeFromQueryParameter({ rangetype: 'relative', from: '300', to: '150' })).toEqual({
        type: 'relative',
        from: 300,
        to: 150,
      });

      expect(() => timeRangeFromQueryParameter({ rangetype: 'relative' } as TimeRangeQueryParameter)).toThrow(
        /Invalid relative range specified/,
      );
    });

    it('handles absolute time ranges', () => {
      expect(
        timeRangeFromQueryParameter({
          rangetype: 'absolute',
          from: '2022-08-03T11:52:00+01:00',
          to: '2022-08-04T11:52:00+01:00',
        }),
      ).toEqual({ type: 'absolute', from: '2022-08-03T11:52:00+01:00', to: '2022-08-04T11:52:00+01:00' });

      expect(timeRangeFromQueryParameter({ rangetype: 'absolute', from: undefined, to: undefined })).toEqual({
        type: 'absolute',
      } as AbsoluteTimeRange);
    });

    it('handles keyword time ranges', () => {
      expect(timeRangeFromQueryParameter({ rangetype: 'keyword', keyword: 'yesterday' })).toEqual({
        type: 'keyword',
        keyword: 'yesterday',
      });

      expect(timeRangeFromQueryParameter({ rangetype: 'keyword', keyword: undefined })).toEqual({ type: 'keyword' });
    });

    it('uses default timezone for keyword time ranges without timezone', () => {
      expect(timeRangeFromQueryParameter({ rangetype: 'keyword', keyword: 'today' }, 'America/New_York')).toEqual({
        type: 'keyword',
        keyword: 'today',
        timezone: 'America/New_York',
      });

      expect(
        timeRangeFromQueryParameter(
          { rangetype: 'keyword', keyword: 'today', timezone: 'Europe/Berlin' },
          'America/New_York',
        ),
      ).toEqual({
        type: 'keyword',
        keyword: 'today',
        timezone: 'Europe/Berlin',
      });
    });
  });
});
