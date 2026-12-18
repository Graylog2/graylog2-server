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

// Fixed font sizes of the Icon `size` prop. They don't change with the surrounding text.
export const ICON_SCALE = {
  xs: '0.875rem',
  sm: '1rem',
  md: '1.125rem',
  lg: '1.25rem',
  xl: '1.5rem',
} as const;

// Secondary fixed sizes for special cases, like illustrations, dropzones and empty states,
// or components that build them in. Don't use them for regular icons.
export const ICON_SCALE_SECONDARY = {
  '2x': '2.25rem',
  'huge': '10rem',
} as const;

const ICON_SIZES = { ...ICON_SCALE, ...ICON_SCALE_SECONDARY } as const;

export const DEFAULT_ICON_SIZE = ICON_SCALE.md;

export default ICON_SIZES;
