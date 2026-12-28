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
import { formatTrafficData } from './TrafficUtils';

describe('TrafficUtils', () => {
  it('sums traffic per UTC day, keyed by the start of the day and sorted ascending', () => {
    const traffic = {
      '2024-03-02T10:00:00.000Z': 5,
      '2024-03-01T23:00:00.000Z': 10,
      '2024-03-01T01:00:00.000Z': 20,
      '2024-03-02T00:00:00.000Z': 1,
    };

    const result = formatTrafficData(traffic);

    expect(Object.entries(result)).toEqual([
      ['2024-03-01T00:00:00.000Z', 30],
      ['2024-03-02T00:00:00.000Z', 6],
    ]);
  });

  it('returns an empty object for empty traffic', () => {
    expect(formatTrafficData({})).toEqual({});
  });
});
