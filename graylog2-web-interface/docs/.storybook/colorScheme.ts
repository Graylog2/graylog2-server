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
import { GLOBALS_UPDATED, SET_GLOBALS } from 'storybook/internal/core-events';
import type { DocsContextProps, Globals } from 'storybook/internal/types';

import { COLOR_SCHEME_DARK, COLOR_SCHEME_LIGHT } from 'theme/sawmill';
import type { ColorScheme } from 'theme/sawmill';

export const COLOR_SCHEME_GLOBAL = 'colorScheme';

export const colorSchemeFromGlobals = (globals: Globals): ColorScheme =>
  globals[COLOR_SCHEME_GLOBAL] === COLOR_SCHEME_LIGHT ? COLOR_SCHEME_LIGHT : COLOR_SCHEME_DARK;

// Docs pages get no globals, but they re-render after every globals update, and the preview channel keeps the
// payload of the last event it emitted.
export const colorSchemeFromChannel = (channel: DocsContextProps['channel']): ColorScheme => {
  const [payload] = channel.last(GLOBALS_UPDATED) ?? channel.last(SET_GLOBALS) ?? [];

  return colorSchemeFromGlobals(payload?.globals ?? {});
};
