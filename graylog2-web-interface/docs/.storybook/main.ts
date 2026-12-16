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
// This file has been automatically migrated to valid ESM format by Storybook.
import path from 'path';
import { fileURLToPath, pathToFileURL } from 'url';
import { createRequire } from 'module';

import type { StorybookConfig } from '@storybook/react-webpack5';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const webInterfaceRoot = path.resolve(__dirname, '../..');

const require = createRequire(pathToFileURL(__filename).href);
const { createBootstrapLessRule, lessRule } = require(path.resolve(webInterfaceRoot, 'webpack/bootstrap-less'));

// style-loader v4 (used by Storybook) dropped function support for `insert`; use a string selector instead
const bootstrapLessRule = createBootstrapLessRule({ insert: 'head' });

// Dependencies resolve their own dependencies from nested node_modules first, like in the web interface build
// (`nestedDependencies` in webpack/core.js). Without it, mermaid gets the wrong d3 packages and fails with
// "Cannot find module 'd3-dsv'", e.g. on pages with the Markdown component.
const nestedDependenciesRule = {
  test: /\.m?js$/,
  include: /[\\/]node_modules[\\/]/,
  resolve: {
    modules: ['node_modules', path.resolve(webInterfaceRoot, 'node_modules')],
  },
};

const config: StorybookConfig = {
  // MDX first, so a component's Docs page comes before its stories in the sidebar.
  stories: ['../stories/**/*.mdx', '../stories/**/*.stories.@(js|jsx|mjs|ts|tsx)'],
  storySorts: [
    {
      method: 'alphabetical',
      order: [
        'Overview',
        'Foundation',
        ['Typography', 'Colors', 'Shadows', 'Icons', 'Content & Writing', 'Spacing & Radius', 'States', 'Animations'],
        'Components',
        'Page Components',
        'Patterns',
      ],
    },
  ],
  addons: ['@storybook/addon-webpack5-compiler-swc', '@storybook/addon-docs'],
  framework: {
    name: '@storybook/react-webpack5',
    options: {},
  },
  webpackFinal: (sbConfig) => ({
    ...sbConfig,
    module: {
      ...sbConfig.module,
      rules: [...(sbConfig.module?.rules ?? []), bootstrapLessRule, lessRule, nestedDependenciesRule],
    },
    resolve: {
      ...sbConfig.resolve,
      modules: [
        path.resolve(webInterfaceRoot, 'src'),
        path.resolve(webInterfaceRoot, 'node_modules'),
        path.resolve(webInterfaceRoot, 'public'),
        ...(sbConfig.resolve?.modules ?? []),
      ],
      alias: {
        ...(sbConfig.resolve?.alias ?? {}),
        '@graylog/server-api': path.resolve(__dirname, 'server-api-mock.js'),
      },
    },
  }),
};

export default config;
