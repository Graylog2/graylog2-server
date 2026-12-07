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
import { Builder } from 'logic/rest/FetchProvider';
import Session from 'logic/session/Session';

import request from './request';

jest.mock('util/URLUtils', () => ({
  qualifyUrl: (url: string) => `http://example.org${url}`,
}));

const mockSetHeaders = jest.fn();
const mockJson = jest.fn();
const mockBuild = jest.fn(() => Promise.resolve({}));
const mockIgnoreUnauthorized = jest.fn(() => ({ build: mockBuild }));

jest.mock('logic/rest/FetchProvider', () => ({
  Builder: jest.fn().mockImplementation(() => ({
    json: (...args: unknown[]) => {
      mockJson(...args);

      return {
        setHeaders: (headers: Record<string, unknown>) => {
          mockSetHeaders(headers);

          return { build: mockBuild, ignoreUnauthorized: mockIgnoreUnauthorized };
        },
      };
    },
  })),
}));

describe('request', () => {
  beforeEach(() => {
    mockSetHeaders.mockClear();
    mockJson.mockClear();
    mockBuild.mockClear();
    mockIgnoreUnauthorized.mockClear();
    // eslint-disable-next-line no-restricted-syntax -- Builder is a class, asMock only takes functions
    (Builder as unknown as jest.Mock).mockClear();
    Session.setUsername('alice');
  });

  afterEach(() => {
    Session.setUsername(undefined);
  });

  it('waits for the login before sending the request', async () => {
    Session.setUsername(undefined);
    let completeLogin: () => void;
    const waitForLogin = jest.spyOn(Session, 'waitForLogin').mockReturnValue(
      new Promise<void>((resolve) => {
        completeLogin = resolve;
      }),
    );

    const response = request('GET', '/foo', null, {}, {});
    await Promise.resolve();

    expect(mockBuild).not.toHaveBeenCalled();

    completeLogin();
    await response;

    expect(mockBuild).toHaveBeenCalledTimes(1);

    waitForLogin.mockRestore();
  });

  it('sends the request right away when it does not require a session', () => {
    Session.setUsername(undefined);

    request('GET', '/foo', null, {}, {}, { requireSession: false });

    expect(mockBuild).toHaveBeenCalledTimes(1);
  });

  it('does not set the session-extension header when no options are provided', () => {
    request('GET', '/foo', null, {}, {});

    expect(mockSetHeaders).toHaveBeenCalledWith({});
  });

  it('does not set the session-extension header when options omit requestShouldExtendSession', () => {
    request('GET', '/foo', null, {}, {}, {});

    expect(mockSetHeaders).toHaveBeenCalledWith({});
  });

  it('opts out of session extension when requestShouldExtendSession is false', () => {
    request('GET', '/foo', null, {}, {}, { requestShouldExtendSession: false });

    expect(mockSetHeaders).toHaveBeenCalledWith({ 'X-Graylog-No-Session-Extension': true });
  });

  it('opts in to session extension when requestShouldExtendSession is true', () => {
    request('GET', '/foo', null, {}, {}, { requestShouldExtendSession: true });

    expect(mockSetHeaders).toHaveBeenCalledWith({ 'X-Graylog-No-Session-Extension': false });
  });

  it('merges caller-provided headers with the session-extension opt-out header', () => {
    request('GET', '/foo', null, {}, { 'X-Custom': 'value' }, { requestShouldExtendSession: false });

    expect(mockSetHeaders).toHaveBeenCalledWith({
      'X-Custom': 'value',
      'X-Graylog-No-Session-Extension': true,
    });
  });

  it('drops headers without a value', () => {
    request('PUT', '/foo', null, {}, { Accept: ['application/json'], 'If-Match': undefined, 'X-Empty': null });

    expect(mockSetHeaders).toHaveBeenCalledWith({ Accept: ['application/json'] });
  });

  it('keeps the redirect for unauthorized requests by default', () => {
    request('GET', '/foo', null, {}, {});

    expect(mockIgnoreUnauthorized).not.toHaveBeenCalled();
    expect(mockBuild).toHaveBeenCalledTimes(1);
  });

  it('ignores unauthorized responses when ignoreUnauthorized is set', () => {
    request('GET', '/foo', null, {}, {}, { ignoreUnauthorized: true });

    expect(mockIgnoreUnauthorized).toHaveBeenCalledTimes(1);
    expect(mockBuild).toHaveBeenCalledTimes(1);
  });

  it('passes method and qualified URL to the Builder', () => {
    request('POST', '/bar', { hello: 'world' }, { q: 'value' }, {});

    expect(Builder).toHaveBeenCalledWith('POST', 'http://example.org/bar?q=value');
    expect(mockJson).toHaveBeenCalledWith({ hello: 'world' });
  });
});
