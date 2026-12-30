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
import resolveEntityUri, { isEntityUri } from './resolveEntityUri';

describe('resolveEntityUri', () => {
  const resolve = jest.fn(([id]: ReadonlyArray<string>) => ({ grnType: 'input', id }));
  const resolvers = [{ uriSegment: 'inputs', resolve }];

  beforeEach(() => resolve.mockClear());

  it.each([
    ['entity:inputs/5f4dcc3b5aa765d61d8327de'],
    ['entity:///inputs/5f4dcc3b5aa765d61d8327de'],
    ['graylog:///inputs/5f4dcc3b5aa765d61d8327de'],
    ['Entity:inputs/5f4dcc3b5aa765d61d8327de'],
    ['Entity:Inputs/5f4dcc3b5aa765d61d8327de'],
  ])('resolves %s', (uri) => {
    expect(resolveEntityUri(uri, resolvers)).toEqual({ grnType: 'input', id: '5f4dcc3b5aa765d61d8327de' });
  });

  it('passes the last path segment to the resolver', () => {
    resolveEntityUri('entity:inputs/node-1/5f4dcc3b5aa765d61d8327de', resolvers);

    expect(resolve).toHaveBeenCalledWith(['5f4dcc3b5aa765d61d8327de']);
  });

  it.each([
    ['a host, reserved for entities of another Graylog', 'entity://inputs/5f4dcc3b5aa765d61d8327de'],
    ['a host before the segment', 'entity://cluster-2/inputs/5f4dcc3b5aa765d61d8327de'],
    ['a single slash', 'entity:/inputs/5f4dcc3b5aa765d61d8327de'],
    ['the legacy scheme with a host', 'graylog://inputs/5f4dcc3b5aa765d61d8327de'],
    ['no segment', 'entity:'],
    ['another scheme', 'https://example.org/inputs/5f4dcc3b5aa765d61d8327de'],
  ])('does not resolve a URI with %s', (_description, uri) => {
    expect(resolveEntityUri(uri, resolvers)).toBeNull();
    expect(resolve).not.toHaveBeenCalled();
  });

  it('does not resolve a segment no resolver claims', () => {
    expect(resolveEntityUri('entity:outputs/5f4dcc3b5aa765d61d8327de', resolvers)).toBeNull();
  });

  it('tells entity URIs from others', () => {
    expect(isEntityUri('entity:inputs/1')).toBe(true);
    expect(isEntityUri('Entity://cluster-2/inputs/1')).toBe(true);
    expect(isEntityUri('graylog:///inputs/1')).toBe(true);
    expect(isEntityUri('https://example.org')).toBe(false);
    expect(isEntityUri('/system/inputs')).toBe(false);
  });
});
