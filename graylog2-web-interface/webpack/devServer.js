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
/* eslint-disable no-undef */
const DEFAULT_API_URL = 'http://localhost:9000';
const apiUrl = process.env.GRAYLOG_API_URL ?? DEFAULT_API_URL;

// eslint-disable-next-line graylog/no-literal-product-name -- HTTP header name
const urlHeader = 'X-Graylog-Server-URL';

const devServer = {
  // Rspack's CLI hides warnings, such as missing exports, from the overlay by default.
  client: { overlay: true },
  hot: true,
  liveReload: true,
  compress: true,
  historyApiFallback: {
    disableDotRule: true,
  },
  proxy: [
    {
      context: ['/api', '/config.js', '/sso', '/.well-known', '/v1/opamp'],
      target: apiUrl,
      ws: true,
      // Skip proxying for /api-browser - it's a frontend route, not an API endpoint
      bypass: (req) => (req.path.startsWith('/api-browser') ? req.path : null),
      onProxyReq: (proxyReq, req) => {
        if (!proxyReq.getHeader(urlHeader)?.trim()) {
          proxyReq.setHeader(urlHeader, `${req.protocol}://${req.get('host')}`);
        }
      },
      onProxyReqWs: (proxyReq, req) => {
        if (!proxyReq.getHeader(urlHeader)?.trim()) {
          proxyReq.setHeader(urlHeader, req.headers.origin || `http://${req.headers.host}`);
        }
      },
    },
  ],
};

module.exports = { DEFAULT_API_URL, devServer };
