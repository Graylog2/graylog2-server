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
import { COLOR_SCHEME_DARK } from '../../THEME_BASE';
import type { ColorScheme } from '../../types';
import type { Shadows } from '../types';

// Light mode uses Mantine's default shadows. They are black at 4-10% opacity, which is barely visible on dark
// surfaces, so dark mode uses the same shadow shapes with a higher opacity.
const DARK_SHADOWS: Shadows = {
  xs: '0 1px 3px rgba(0, 0, 0, 0.2), 0 1px 2px rgba(0, 0, 0, 0.35)',
  sm: '0 1px 3px rgba(0, 0, 0, 0.2), rgba(0, 0, 0, 0.2) 0 10px 15px -5px, rgba(0, 0, 0, 0.15) 0 7px 7px -5px',
  md: '0 1px 3px rgba(0, 0, 0, 0.2), rgba(0, 0, 0, 0.2) 0 20px 25px -5px, rgba(0, 0, 0, 0.15) 0 10px 10px -5px',
  lg: '0 1px 3px rgba(0, 0, 0, 0.2), rgba(0, 0, 0, 0.2) 0 28px 23px -7px, rgba(0, 0, 0, 0.15) 0 12px 12px -7px',
  xl: '0 1px 3px rgba(0, 0, 0, 0.2), rgba(0, 0, 0, 0.2) 0 36px 28px -7px, rgba(0, 0, 0, 0.15) 0 17px 17px -7px',
};

const shadows = (colorScheme: ColorScheme): Shadows | undefined =>
  colorScheme === COLOR_SCHEME_DARK ? DARK_SHADOWS : undefined;

export default shadows;
