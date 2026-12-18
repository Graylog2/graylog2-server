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
import type { StyledComponentsTheme } from '../types';
import type { ColorScheme } from '../../types';
import { COLOR_SCHEME_LIGHT } from '../../THEME_BASE';
import type { MantineColors } from '../../mantine/types';
import { opacify } from '../../utils';

const inputColors = (
  completeGlobal: StyledComponentsTheme['colors']['global'],
  colorScheme: ColorScheme,
  colors: MantineColors,
  primaryTextColor: string,
  secondaryTextColor: string,
  // Input fields use the border 1 token, like other bordered components.
  border: string,
  // Disabled fields use the disabled filled component background, like disabled buttons.
  disabledBackground: string,
  // The focus border uses the filled blue component background, the color of primary buttons.
  focusBorder: string,
  // Fields with an error use the filled red component background for the border and the message.
  errorBorder: string,
) => {
  const background = colorScheme === COLOR_SCHEME_LIGHT ? completeGlobal.contentBackground : colors.gray[7];

  // A crisp 3px ring outside the border, in the border color at reduced opacity, without blur.
  const ring = (color: string, opacity: number) => `0 0 0 3px ${opacify(color, opacity)}`;
  // The rings are 20% in light mode and 40% in dark mode, so they stay visible on dark backgrounds.
  const ringOpacity = colorScheme === COLOR_SCHEME_LIGHT ? 0.2 : 0.4;

  return {
    background,
    backgroundDisabled: disabledBackground,
    border,
    borderFocus: focusBorder,
    borderError: errorBorder,
    boxShadow: ring(focusBorder, ringOpacity),
    boxShadowError: ring(errorBorder, ringOpacity),
    color: primaryTextColor,
    placeholder: secondaryTextColor,
  };
};

export default inputColors;
