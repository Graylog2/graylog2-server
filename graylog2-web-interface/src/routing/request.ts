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
import Qs from 'qs';

import { Builder } from 'logic/rest/FetchProvider';
import CancellablePromise from 'logic/rest/CancellablePromise';
import Session from 'logic/session/Session';
import * as URLUtils from 'util/URLUtils';
import type { Method } from 'routing/types';

type Query = { [key: string]: string | number | boolean | string[] };
type Headers = { [key: string]: string | number | boolean | string[] };
export type RequestOptions = {
  requestShouldExtendSession?: boolean;
  // Like `fetch`, requests wait for the login unless this is `false`.
  requireSession?: boolean;
  // Like `Builder.ignoreUnauthorized`: a 403 does not redirect to the unauthorized page.
  ignoreUnauthorized?: boolean;
};

const headersFromOptions = (options: RequestOptions): Headers => {
  if (options && 'requestShouldExtendSession' in options) {
    // eslint-disable-next-line graylog/no-literal-product-name -- HTTP header name expected by the backend
    return { 'X-Graylog-No-Session-Extension': !(options?.requestShouldExtendSession ?? true) };
  }

  return {};
};
const request = (
  method: Method,
  path: string,
  body: any,
  query: Query,
  headers: Headers,
  options: RequestOptions = {},
) => {
  const pathWithQueryParameters =
    Object.entries(query).length > 0 ? `${path}?${Qs.stringify(query, { indices: false })}` : path;

  const optionHeaders = headersFromOptions(options);
  // Optional header parameters of generated stubs are undefined when not passed; fetch would send them as "undefined".
  const _headers: Headers = Object.fromEntries(
    Object.entries({ ...headers, ...optionHeaders }).filter(([, value]) => value !== undefined && value !== null),
  );

  const promise = () => {
    const builder = new Builder(method, URLUtils.qualifyUrl(pathWithQueryParameters)).json(body).setHeaders(_headers);

    return (options.ignoreUnauthorized ? builder.ignoreUnauthorized() : builder).build();
  };

  if (options.requireSession === false || Session.isLoggedIn()) {
    return promise();
  }

  return CancellablePromise.of(Session.waitForLogin().then(promise));
};

export default request;
