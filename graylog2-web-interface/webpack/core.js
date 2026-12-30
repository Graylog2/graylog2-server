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
const crypto = require('crypto');
const path = require('path');

const { rspack } = require('@rspack/core');
const { ReactRefreshRspackPlugin } = require('@rspack/plugin-react-refresh');
const { merge } = require('webpack-merge');
const { EsbuildPlugin } = require('esbuild-loader');
const ForkTsCheckerWebpackPlugin = require('fork-ts-checker-webpack-plugin');
const { defineReactCompilerLoaderOption, reactCompilerLoader } = require('react-compiler-webpack');

const RspackCycloneDxPlugin = require('./RspackCycloneDxPlugin');
const { BOOTSTRAP_CSS } = require('./bootstrap-css');

const disableTsc = process.env.disable_tsc === 'true';
const parallel = process.env.disable_parallel_loaders !== 'true';

const getCssLoaderOptions = (target) => {
  // Development
  if (target === 'start') {
    return {
      modules: {
        localIdentName: '[name]__[local]--[hash:base64:5]',
        mode: 'global',
      },
    };
  }

  return {
    modules: {
      mode: 'global',
    },
  };
};

const sortChunks = (c1, c2) => {
  // Render the polyfill chunk first
  if (c1 === 'polyfill') {
    return -1;
  }

  if (c2 === 'polyfill') {
    return 1;
  }

  if (c1 === 'app') {
    return 1;
  }

  if (c2 === 'app') {
    return -1;
  }

  return 0;
};

const esbuildLoader = (supportedBrowsers) => ({
  parallel,
  loader: 'esbuild-loader',
  options: {
    // Configs loaded as TypeScript pass a proxy, which can not be sent to the parallel loader's worker.
    target: [...supportedBrowsers],
  },
});

// `BABEL_ENV` contains the name of the yarn script, so the environment check would fail.
const reactRefresh = [require.resolve('react-refresh/babel'), { skipEnvCheck: true }];

const reactCompiler = (target) => ({
  parallel,
  loader: reactCompilerLoader,
  options: defineReactCompilerLoaderOption({
    target: '18',
    ...(target.startsWith('start') ? { babelTransFormOpt: { plugins: [reactRefresh] } } : {}),
  }),
});

const rules = (target, supportedBrowsers) => [
  {
    test: /\.[jt]s(x)?$/,
    use: [reactCompiler(target), esbuildLoader(supportedBrowsers)],
    exclude: /node_modules\/(?!(@react-hook|uuid|@?react-leaflet|graylog-web-plugin))|\.node_cache/,
  },
  {
    test: /\.(svg)(\?.+)?$/,
    type: 'asset/resource',
  },
  {
    test: /\.(woff(2)?|ttf|eot)(\?.+)?$/,
    type: 'asset/resource',
  },
  {
    test: /\.(png|gif|jpg|jpeg)(\?.+)?$/,
    type: 'asset',
  },
  {
    test: /\.css$/,
    exclude: [/(\.lazy|leaflet)\.css$/, BOOTSTRAP_CSS],
    use: [
      'style-loader',
      {
        loader: 'css-loader',
        options: getCssLoaderOptions(target),
      },
    ],
  },
  {
    test: /(\.lazy|leaflet)\.css$/,
    use: [
      { loader: 'style-loader', options: { injectType: 'lazyStyleTag' } },
      {
        loader: 'css-loader',
        options: getCssLoaderOptions(target),
      },
    ],
  },
];

// Dependencies resolve their own dependencies like Node does, from nested node_modules first. E.g. plotly.js and mermaid
// need different major versions of the same d3 packages. Plugins also bundle dependencies of the web interface.
const nestedDependencies = (rootPath, webInterfaceRoot) => ({
  test: /\.m?js$/,
  include: /[\\/]node_modules[\\/]/,
  resolve: {
    modules: ['node_modules', path.resolve(rootPath, 'node_modules'), path.resolve(webInterfaceRoot, 'node_modules')],
  },
});

const config = (target, appPath, rootPath, webInterfaceRoot, supportedBrowsers) => {
  const MANIFESTS_PATH = path.resolve(webInterfaceRoot, 'manifests');
  const VENDOR_MANIFEST_PATH = path.resolve(MANIFESTS_PATH, 'vendor-manifest.json');
  const BUILD_PATH = path.resolve(rootPath, 'target/web/build');

  // Avoids collisions between chunks of the web interface and of plugins.
  const chunkPrefix = crypto.randomBytes(4).toString('hex');

  const baseConfig = {
    output: {
      path: BUILD_PATH,
      filename: '[name].[chunkhash].js',
      chunkFilename: `${chunkPrefix}-[id].[chunkhash].js`,
    },
    resolve: {
      // you can now require('file') instead of require('file.coffee')
      extensions: ['.js', '.json', '.jsx', '.ts', '.tsx'],
      modules: [appPath, path.resolve(rootPath, 'node_modules'), path.resolve(rootPath, 'public')],
      alias: {
        '@graylog/server-api': path.resolve(webInterfaceRoot, 'target', 'api'),
      },
    },
    module: {
      parser: { javascript: { exportsPresence: 'warn' } },
      rules: [...rules(target, supportedBrowsers), nestedDependencies(rootPath, webInterfaceRoot)],
    },
    resolveLoader: { modules: [path.join(webInterfaceRoot, 'node_modules')] },
    devtool: 'source-map',
    plugins: [
      new rspack.ProvidePlugin({
        Buffer: ['buffer', 'Buffer'],
      }),
      new rspack.ids.HashedModuleIdsPlugin({
        // React Refresh needs different ids for web interface modules which are also part of a plugin.
        context: rootPath,
        hashFunction: 'sha256',
        hashDigestLength: 8,
      }),
      new rspack.DllReferencePlugin({ manifest: VENDOR_MANIFEST_PATH, context: webInterfaceRoot }),
      new rspack.DefinePlugin({
        FEATURES: JSON.stringify(process.env.FEATURES),
      }),
    ],
  };

  if (target === 'start') {
    return merge(baseConfig, {
      mode: 'development',
      devtool: 'cheap-module-source-map',
      output: {
        filename: '[name].js',
        chunkFilename: `${chunkPrefix}-[id].js`,
        publicPath: '/',
      },
      plugins: [
        new rspack.DefinePlugin({
          DEVELOPMENT: true,
        }),
        // All bundles share the runtime from the vendor bundle, so it needs to be set up only once.
        new ReactRefreshRspackPlugin({ library: 'graylog' }),
        ...(disableTsc
          ? []
          : [
              new ForkTsCheckerWebpackPlugin({
                typescript: {
                  memoryLimit: 4096,
                },
              }),
            ]),
      ],
    });
  }

  if (target.startsWith('build')) {
    return merge(baseConfig, {
      mode: 'production',
      optimization: {
        splitChunks: {
          chunks: 'all',
          minSize: 20000,
          minRemainingSize: 0,
          minChunks: 1,
          maxAsyncRequests: 30,
          maxInitialRequests: 30,
          enforceSizeThreshold: 50000,
          usedExports: true,
          cacheGroups: {
            defaultVendors: {
              test: /[\\/]node_modules[\\/]/,
              priority: -10,
              reuseExistingChunk: true,
            },
            default: {
              minChunks: 2,
              priority: -20,
              reuseExistingChunk: true,
            },
          },
        },
        moduleIds: 'deterministic',
        minimizer: [
          new EsbuildPlugin({
            target: supportedBrowsers,
          }),
        ],
      },
      plugins: [
        new rspack.DefinePlugin({
          'process.env.NODE_ENV': JSON.stringify('production'),
        }),
        // Create SBOM files for graylog-server frontend dependencies.
        new RspackCycloneDxPlugin({
          specVersion: '1.5',
          rootComponentAutodetect: false,
          rootComponentType: 'application',
          rootComponentName: 'graylog-server',
          outputLocation: '../cyclonedx-core',
          includeWellknown: false,
        }),
      ],
    });
  }

  return baseConfig;
};

module.exports = { rules, config, sortChunks };
