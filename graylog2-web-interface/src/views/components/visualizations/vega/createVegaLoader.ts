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

export type IsAllowlisted = (url: string) => Promise<boolean>;

const HTTP_OPTIONS: RequestInit = { mode: 'cors', credentials: 'omit', referrerPolicy: 'no-referrer' };

const isHttpUrl = (href: string) => /^https?:\/\/[^/]/i.test(href);

/**
 * Restricts the URLs a Vega specification uses for data, images and links to absolute http(s) URLs
 * which pass the URL allowlist. Requests are sent without credentials.
 */
const createVegaLoader = (base: Loader, isAllowlisted: IsAllowlisted, onBlocked: (url: string) => void): Loader => {
  const checks = new Map<string, Promise<boolean>>();
  const check = (url: string) => {
    if (!checks.has(url)) {
      checks.set(
        url,
        isAllowlisted(url).catch(() => false),
      );
    }

    return checks.get(url);
  };

  return {
    ...base,
    sanitize: async (uri, options) => {
      const result = await base.sanitize(uri, options);

      if (!isHttpUrl(result.href) || !(await check(result.href))) {
        onBlocked(uri);
        throw new Error(`URL is not allowlisted: ${uri}`);
      }

      return options?.context === 'href' ? { ...result, target: '_blank', rel: 'noopener noreferrer' } : result;
    },
    http: (uri, options) => base.http(uri, { ...options, ...HTTP_OPTIONS }),
  };
};

export default createVegaLoader;
