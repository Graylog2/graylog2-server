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
import { COLOR_SCHEME_DARK, COLOR_SCHEME_LIGHT } from 'theme/sawmill';
import type { ColorScheme } from 'theme/sawmill';

const prefersDarkMode = window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches;

export type LegacyColorScheme = 'teint' | 'noir';
export type PreferencesThemeMode = 'themeMode';

const PREFERENCES_THEME_MODE: PreferencesThemeMode = 'themeMode';
const ROOT_FONT_SIZE = 16; // This value is also being maintained as @font-size-base in bootstrap-config.js

const LEGACY_COLOR_SCHEME_LIGHT = 'teint';
const LEGACY_COLOR_SCHEME_DARK = 'noir';
const DEFAULT_THEME_MODE: ColorScheme = prefersDarkMode ? COLOR_SCHEME_DARK : COLOR_SCHEME_LIGHT;
const LEGACY_DEFAULT_THEME_MODE: LegacyColorScheme = prefersDarkMode
  ? LEGACY_COLOR_SCHEME_DARK
  : LEGACY_COLOR_SCHEME_LIGHT;
const COLOR_SCHEMES: Array<ColorScheme> = [COLOR_SCHEME_LIGHT, COLOR_SCHEME_DARK];
// Input fields use the same corner radius as buttons.
const INPUT_BORDER_RADIUS = 'var(--mantine-radius-xxs)';
// Duration and easing of the animated change between the default and the hover state. Every element with a hover
// state uses it, for its background, border and text color. See Foundation/States in the graylog-luma design system.
const HOVER_TRANSITION = '250ms ease';
const NAV_ITEM_HEIGHT = '50px';
const NAV_ITEM_LINE_HEIGHT = '20px';

const NAV_LOGO_HEIGHT = '30px';

const MAX_NAV_LOGO_WIDTH = '120px';

const MAX_NAV_ICON_WIDTH = '30px';

const NAVBAR_GAP = 15;

export {
  DEFAULT_THEME_MODE,
  LEGACY_DEFAULT_THEME_MODE,
  LEGACY_COLOR_SCHEME_DARK,
  LEGACY_COLOR_SCHEME_LIGHT,
  PREFERENCES_THEME_MODE,
  ROOT_FONT_SIZE,
  COLOR_SCHEME_LIGHT,
  COLOR_SCHEME_DARK,
  COLOR_SCHEMES,
  INPUT_BORDER_RADIUS,
  HOVER_TRANSITION,
  NAV_ITEM_HEIGHT,
  NAV_ITEM_LINE_HEIGHT,
  NAV_LOGO_HEIGHT,
  MAX_NAV_LOGO_WIDTH,
  MAX_NAV_ICON_WIDTH,
  NAVBAR_GAP,
};
