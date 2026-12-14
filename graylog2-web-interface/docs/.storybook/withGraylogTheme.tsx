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
import React from 'react';
import 'preload';
import 'theme/theme-styles';
import 'bootstrap/less/bootstrap.less';
import type { Decorator } from '@storybook/react';
import { createGlobalStyle, css } from 'styled-components';

import GraylogThemeProvider from 'theme/GraylogThemeProvider';
import GlobalThemeStyles from 'theme/GlobalThemeStyles';

import { colorSchemeFromGlobals } from './colorScheme';

const StoryBodyBackground = createGlobalStyle(
  ({ theme }) => css`
    body {
      background-color: ${theme.colors.global.contentBackground};
    }
  `,
);

export const withGraylogTheme: Decorator = (Story, { globals }) => {
  const colorScheme = colorSchemeFromGlobals(globals);

  return (
    <GraylogThemeProvider initialThemeModeOverride={colorScheme} key={colorScheme} userIsLoggedIn={true}>
      <GlobalThemeStyles />
      <StoryBodyBackground />
      <Story />
    </GraylogThemeProvider>
  );
};
