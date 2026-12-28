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
import formatFailureReasons from 'util/formatFailureReasons';

describe('formatFailureReasons', () => {
  it('lists each distinct reason once and drops empty ones', () => {
    expect(formatFailureReasons(['Too many.', undefined, 'Too many.', '', 'No stream.'])).toBe('Too many. No stream.');
  });

  it('shows at most three reasons and counts the rest', () => {
    expect(formatFailureReasons(['A.', 'B.', 'C.', 'D.', 'E.'])).toBe('A. B. C. And 2 more reasons.');
    expect(formatFailureReasons(['A.', 'B.', 'C.', 'D.'])).toBe('A. B. C. And 1 more reason.');
  });

  it('is empty without reasons', () => {
    expect(formatFailureReasons([])).toBe('');
    expect(formatFailureReasons([undefined])).toBe('');
  });
});
