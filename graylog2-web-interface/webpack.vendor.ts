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
import path from 'path';

import { rspack } from '@rspack/core';
import AssetsPlugin from 'assets-webpack-plugin';
import { merge } from 'webpack-merge';
import { EsbuildPlugin } from 'esbuild-loader';

import vendorModules from './vendor.modules';
import supportedBrowsers from './supportedBrowsers';
import RspackCycloneDxPlugin from './webpack/RspackCycloneDxPlugin';

const ROOT_PATH = path.resolve(__dirname);
const BUILD_PATH = path.resolve(ROOT_PATH, 'target/web/build');
const MANIFESTS_PATH = path.resolve(ROOT_PATH, 'manifests');

const TARGET = process.env.npm_lifecycle_event || 'build';
process.env.BABEL_ENV = TARGET;

export const DEFAULT_API_URL = 'http://localhost:9000';
const apiUrl = process.env.GRAYLOG_API_URL ?? DEFAULT_API_URL;

// eslint-disable-next-line no-console
console.error('Building vendor bundle.');

const webpackConfig = {
  mode: 'development',
  name: 'vendor',
  entry: {
    // The config loader wraps this array in a proxy, which Rspack does not accept.
    vendor: [...vendorModules],
  },
  output: {
    publicPath: '',
    path: BUILD_PATH,
    filename: '[name].js',
    // A global `var` could be renamed by the minifier, which keeps the DLL from being found.
    library: { name: '__[name]', type: 'window' },
    clean: {
      keep: /vendor-module\.json/,
    },
  },
  optimization: {
    moduleIds: false,
  },
  plugins: [
    // Keeps module ids identical across development and production builds, plugins refer to them.
    new rspack.ids.HashedModuleIdsPlugin({
      hashFunction: 'sha256',
      hashDigestLength: 8,
    }),
    new rspack.DllPlugin({
      path: path.resolve(MANIFESTS_PATH, '[name]-manifest.json'),
      name: '__[name]',
    }),
    new AssetsPlugin({
      filename: 'vendor-module.json',
      useCompilerPath: true,
      processOutput(assets) {
        const jsfiles = [];
        const cssfiles = [];
        const chunks = {};

        Object.keys(assets).forEach((chunk) => {
          if (assets[chunk].js) {
            jsfiles.push(assets[chunk].js);
          }

          if (assets[chunk].css) {
            jsfiles.push(assets[chunk].css);
          }

          chunks[chunk] = {
            size: 0,
            entry: assets[chunk].js,
            css: assets[chunk].css || [],
          };
        });

        return JSON.stringify({
          files: {
            js: jsfiles,
            css: cssfiles,
            chunks: chunks,
          },
        });
      },
    }),
  ],
};

let defaultExport = webpackConfig;

// eslint-disable-next-line graylog/no-literal-product-name -- HTTP header name
const urlHeader = 'X-Graylog-Server-URL';

if (TARGET === 'start') {
  defaultExport = merge(webpackConfig, {
    devServer: {
      // Rspack's CLI hides warnings, such as missing exports, from the overlay by default.
      client: { overlay: true },
      hot: false,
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
    },
  });
}

if (TARGET.startsWith('build')) {
  defaultExport = merge(webpackConfig, {
    mode: 'production',
    optimization: {
      concatenateModules: false,
      sideEffects: false,
      minimizer: [
        new EsbuildPlugin({
          format: 'cjs',
          target: supportedBrowsers,
        }),
      ],
    },
    plugins: [
      new rspack.DefinePlugin({
        'process.env.NODE_ENV': JSON.stringify('production'),
      }),
      new rspack.LoaderOptionsPlugin({
        minimize: true,
      }),
      // Create SBOM files for graylog-server frontend dependencies.
      new RspackCycloneDxPlugin({
        specVersion: '1.5',
        rootComponentAutodetect: false,
        rootComponentType: 'application',
        rootComponentName: 'graylog-server',
        outputLocation: '../cyclonedx-vendor',
        includeWellknown: false,
      }),
    ],
    output: {
      filename: '[name].[chunkhash].js',
    },
  });
}

export default defaultExport;
