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
import type { Loader } from 'vega';

import createVegaLoader from './createVegaLoader';

const createBase = (): Loader => ({
  load: jest.fn(),
  sanitize: jest.fn(async (uri: string) => ({ href: uri })),
  http: jest.fn(async () => 'data'),
  file: jest.fn(),
});

describe('createVegaLoader', () => {
  const allowed = 'https://allowed.example.org/data.json';
  const isAllowlisted = jest.fn(async (url: string) => url === allowed);

  it('allows allowlisted http(s) URLs', async () => {
    const onBlocked = jest.fn();
    const vegaLoader = createVegaLoader(createBase(), isAllowlisted, onBlocked);

    await expect(vegaLoader.sanitize(allowed, { context: 'image' })).resolves.toEqual({ href: allowed });
    expect(onBlocked).not.toHaveBeenCalled();
  });

  it.each([
    'https://evil.example.org/collect',
    'data/cars.json',
    'data:text/html,<script>alert(1)</script>',
    'file:///etc/passwd',
  ])('blocks %s', async (url) => {
    const onBlocked = jest.fn();
    const vegaLoader = createVegaLoader(createBase(), isAllowlisted, onBlocked);

    await expect(vegaLoader.sanitize(url, { context: 'href' })).rejects.toThrow(`URL is not allowlisted: ${url}`);
    expect(onBlocked).toHaveBeenCalledWith(url);
  });

  it('blocks URLs when the allowlist check fails', async () => {
    const vegaLoader = createVegaLoader(createBase(), () => Promise.reject(new Error('offline')), jest.fn());

    await expect(vegaLoader.sanitize(allowed, { context: 'image' })).rejects.toThrow();
  });

  it('checks every URL only once', async () => {
    const check = jest.fn(async () => true);
    const vegaLoader = createVegaLoader(createBase(), check, jest.fn());

    await vegaLoader.sanitize(allowed, { context: 'image' });
    await vegaLoader.sanitize(allowed, { context: 'image' });

    expect(check).toHaveBeenCalledTimes(1);
  });

  it('opens links in a new window without referrer', async () => {
    const vegaLoader = createVegaLoader(createBase(), isAllowlisted, jest.fn());

    await expect(vegaLoader.sanitize(allowed, { context: 'href' })).resolves.toEqual({
      href: allowed,
      target: '_blank',
      rel: 'noopener noreferrer',
    });
  });

  it('sends requests without credentials', async () => {
    const base = createBase();
    const vegaLoader = createVegaLoader(base, isAllowlisted, jest.fn());

    await vegaLoader.http(allowed, { credentials: 'include', headers: { 'X-Test': '1' } });

    expect(base.http).toHaveBeenCalledWith(allowed, {
      credentials: 'omit',
      mode: 'cors',
      referrerPolicy: 'no-referrer',
      headers: { 'X-Test': '1' },
    });
  });
});
