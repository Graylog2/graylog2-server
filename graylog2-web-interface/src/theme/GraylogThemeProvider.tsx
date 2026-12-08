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
import * as React from 'react';
import { ThemeProvider } from 'styled-components';
import { MantineProvider } from '@mantine/core';
import type { CSSVariablesResolver } from '@mantine/core';

import type { ColorScheme } from 'theme/sawmill';
import useThemes from 'theme/hooks/useThemes';

import ColorSchemeContext from './ColorSchemeContext';

type Props = {
  children: React.ReactNode;
  initialThemeModeOverride?: ColorScheme;
  userIsLoggedIn: boolean;
};

const GraylogThemeProvider = ({ children, initialThemeModeOverride = undefined, userIsLoggedIn }: Props) => {
  const { scTheme, mantineTheme, colorScheme } = useThemes(initialThemeModeOverride, userIsLoggedIn);
  // Disabled Mantine components use text.disabled for their text, like all other disabled components.
  const disabledText = { '--mantine-color-disabled-color': scTheme.colors.text.disabled };
  const cssVariablesResolver: CSSVariablesResolver = () => ({ variables: {}, light: disabledText, dark: disabledText });

  return (
    <ColorSchemeContext.Provider value={colorScheme}>
      <MantineProvider theme={mantineTheme} forceColorScheme={colorScheme} cssVariablesResolver={cssVariablesResolver}>
        <ThemeProvider theme={scTheme}>{children}</ThemeProvider>
      </MantineProvider>
    </ColorSchemeContext.Provider>
  );
};

export default GraylogThemeProvider;
