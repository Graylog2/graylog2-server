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
import type { MantineTheme } from './types';
import colorShades from './utils/colorShades';
import darkShadows from './utils/shadows';
import Theme from './generated/theme.json';
import { PRIMARY_SHADES } from './Constants';

import type { CustomColors } from '../types';

const PRIMARY_COLOR = 'info';
const DEFAULT_RADIUS = 0;
// Luma corner radius tokens from Figma. Mantine adds its defaults for xs (2px) and xl (32px), which are not Luma tokens.
const RADIUS = {
  xxs: '0.25rem', // 4px
  sm: '0.375rem', // 6px
  md: '0.5rem', // 8px
  lg: '0.625rem', // 10px
};

const Sawmill = ({
  colorScheme,
  customColors,
}: {
  colorScheme: MantineTheme['colorScheme'];
  changeColorScheme?: (newColorScheme: MantineTheme['colorScheme']) => void;
  customColors?: CustomColors | undefined;
}): MantineTheme => ({
  // No pressed effect: Mantine's default class moves buttons and links down by 1px while they are pressed.
  activeClassName: '',
  defaultRadius: DEFAULT_RADIUS,
  radius: RADIUS,
  breakpoints: Theme.breakpoints,
  colors: colorShades(colorScheme, customColors?.variant),
  colorScheme,
  fontFamily: Theme.fontFamily,
  fontFamilyMonospace: Theme.fontFamilyMonospace,
  fontSizes: Theme.fontSizes,
  headings: Theme.headings,
  other: {
    customColors,
  },
  primaryColor: PRIMARY_COLOR,
  primaryShade: PRIMARY_SHADES,
  spacing: Theme.spacing,
  // Only dark mode overrides the shadows. Passing `shadows: undefined` would remove Mantine's default shadows.
  ...(darkShadows(colorScheme) ? { shadows: darkShadows(colorScheme) } : {}),
});

export type { MantineTheme } from './types';
export default Sawmill;
