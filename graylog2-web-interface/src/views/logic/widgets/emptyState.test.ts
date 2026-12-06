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
import { DEFAULT_EMPTY_STATE_MARKDOWN, EMPTY_STATE_MAX_LENGTH, resolveEmptyState } from './emptyState';

describe('DEFAULT_EMPTY_STATE_MARKDOWN', () => {
  it('separates the title and the sentence with a blank line', () => {
    expect(DEFAULT_EMPTY_STATE_MARKDOWN).toBe(
      '**No data found**\n\nThis widget returned no results for the query and selected time range.',
    );
  });
});

describe('resolveEmptyState', () => {
  it('returns the default text when the empty state is undefined', () => {
    expect(resolveEmptyState({ emptyState: undefined })).toBe(DEFAULT_EMPTY_STATE_MARKDOWN);
  });

  it('returns the default text when the empty state is an empty string', () => {
    expect(resolveEmptyState({ emptyState: '' })).toBe(DEFAULT_EMPTY_STATE_MARKDOWN);
  });

  it('returns the default text when the empty state is whitespace only', () => {
    expect(resolveEmptyState({ emptyState: '  \n ' })).toBe(DEFAULT_EMPTY_STATE_MARKDOWN);
  });

  it('returns a custom text unchanged, including surrounding whitespace', () => {
    expect(resolveEmptyState({ emptyState: ' **custom**\n' })).toBe(' **custom**\n');
  });
});

describe('EMPTY_STATE_MAX_LENGTH', () => {
  it('matches the limit of the backend', () => {
    expect(EMPTY_STATE_MAX_LENGTH).toBe(4000);
  });
});
