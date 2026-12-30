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
/* eslint-disable @typescript-eslint/no-require-imports,no-undef */
const path = require('path');

const { merge } = require('webpack-merge');
const HtmlWebpackPlugin = require('html-webpack-plugin');

const TARGET = process.env.npm_lifecycle_event || 'build';

function getPluginFullName(fqcn) {
  return `plugin.${fqcn}`;
}

function PluginWebpackConfig(defaultRootPath, fqcn, _options, additionalConfig) {
  const defaultOptions = {
    root_path: defaultRootPath,
    src_path: path.resolve(defaultRootPath, 'src/web'),
    entry_path: path.resolve(defaultRootPath, 'src/web/index.jsx'),
    build_path: path.resolve(defaultRootPath, 'target/web/build'),
  };

  const options = merge(defaultOptions, _options);
  /* eslint-disable global-require */
  const { rspack } = require(require.resolve('@rspack/core', { paths: [options.web_src_path] }));
  const core = require(path.resolve(options.web_src_path, 'webpack/core'));
  const supportedBrowsers = require(path.resolve(options.web_src_path, 'supportedBrowsers'));
  /* eslint-enable global-require */

  // Passing the path instead of the content defers reading it until the vendor bundle is built.
  const VENDOR_MANIFEST = path.resolve(options.web_src_path, 'manifests', 'vendor-manifest.json');

  const plugins = [
    new rspack.DllReferencePlugin({ manifest: VENDOR_MANIFEST, context: options.root_path }),
    new HtmlWebpackPlugin({
      filename: `${getPluginFullName(fqcn)}.module.json`,
      inject: false,
      template: path.resolve(options.web_src_path, 'templates', 'module.json.template'),
    }),
  ];
  const fullPluginName = getPluginFullName(fqcn);

  const config = merge(
    {
      name: fullPluginName,
      dependencies: ['vendor'],
      entry: {
        [fullPluginName]: options.entry_path,
      },
      output: {
        path: options.build_path,
        // Defaults to the package in the working directory, which is the web interface for the dev server.
        uniqueName: fullPluginName,
      },
      plugins: plugins,
      resolve: {
        modules: [path.resolve(options.web_src_path, 'src'), path.resolve(options.web_src_path, 'node_modules')],
      },
    },
    core.config(TARGET, options.src_path, options.root_path, options.web_src_path, supportedBrowsers),
  );

  if (additionalConfig) {
    return merge(config, additionalConfig);
  }

  return config;
}

module.exports = PluginWebpackConfig;
