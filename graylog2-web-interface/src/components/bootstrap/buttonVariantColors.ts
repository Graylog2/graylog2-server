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
import { darken, rgba, toRgba } from '@mantine/core';
import type { DefaultTheme } from 'styled-components';

import type { ColorVariant } from 'theme/sawmill';

export const BUTTON_VARIANTS = ['filled', 'light', 'outlined'] as const;
/** Icon buttons also have the subtle variant: no background or border, only the icon. */
export const ICON_BUTTON_VARIANTS = [...BUTTON_VARIANTS, 'subtle'] as const;
export type ButtonVariant = (typeof ICON_BUTTON_VARIANTS)[number];

type LumaColor = 'blue' | 'gray' | 'red';

const LUMA_COLORS: Partial<Record<ColorVariant, LumaColor>> = {
  primary: 'blue',
  default: 'gray',
  gray: 'gray',
  danger: 'red',
};

const SECONDARY_BACKGROUNDS = { blue: 'cyan', gray: 'gray', red: 'red' } as const;

// Hover backgrounds follow Mantine's Button variants, with more contrast than Mantine's defaults:
// filled darkens the background by 15% (Mantine: 10%),
// light raises the opacity of its tinted background by half (10% -> 15%, Mantine: 12%),
// outline and subtle add a 10% tint of the text color (Mantine: 5%).
const FILLED_HOVER_DARKEN = 0.15;
const LIGHT_HOVER_OPACITY_FACTOR = 1.5;
const OUTLINE_HOVER_OPACITY = 0.1;

const lightHover = (background: string) => {
  const { r, g, b, a } = toRgba(background);

  return `rgba(${r}, ${g}, ${b}, ${Math.min(1, a * LIGHT_HOVER_OPACITY_FACTOR)})`;
};

export type VariantColors = {
  text: string;
  background: string;
  hoverBackground: string;
  border: string;
  disabledBackground: string;
  disabledBorder: string;
};

/**
 * Luma button colors for a style and variant. Text and icons use the text accents, filled buttons the filled
 * component backgrounds, light buttons the secondary ones and outlined buttons the `buttons.<color>.outlined.border`
 * tokens (border 1 when disabled). Only gray and red buttons are outlined, blue outlined buttons fall back to filled.
 * Subtle buttons have no background or border, only a tinted background on hover.
 * Returns undefined for styles without Luma colors (link and transparent).
 */
const buttonVariantColors = (
  colors: DefaultTheme['colors'],
  style: string,
  variant: ButtonVariant,
): VariantColors | undefined => {
  const luma = LUMA_COLORS[style as ColorVariant];

  if (!luma) {
    return undefined;
  }

  const { filled, secondary } = colors.componentBackgrounds;
  const filledColors = {
    text: colors.textAccents.default,
    background: filled[luma],
    hoverBackground: darken(filled[luma], FILLED_HOVER_DARKEN),
    border: 'transparent',
    disabledBackground: filled.disabled,
    disabledBorder: 'transparent',
  };

  switch (variant) {
    case 'light':
      return {
        text: colors.textAccents[luma],
        background: secondary[SECONDARY_BACKGROUNDS[luma]],
        hoverBackground: lightHover(secondary[SECONDARY_BACKGROUNDS[luma]]),
        border: 'transparent',
        disabledBackground: secondary.disabled,
        disabledBorder: 'transparent',
      };
    case 'subtle':
      return {
        text: colors.textAccents[luma],
        background: 'transparent',
        hoverBackground: rgba(colors.textAccents[luma], OUTLINE_HOVER_OPACITY),
        border: 'transparent',
        disabledBackground: 'transparent',
        disabledBorder: 'transparent',
      };
    case 'outlined':
      // Blue buttons have no outlined variant, they fall back to filled.
      if (luma === 'blue') {
        return filledColors;
      }

      return {
        text: colors.textAccents[luma],
        background: 'transparent',
        hoverBackground: rgba(colors.textAccents[luma], OUTLINE_HOVER_OPACITY),
        border: colors.buttons[luma].outlined.border,
        disabledBackground: 'transparent',
        disabledBorder: colors.border[1],
      };
    case 'filled':
    default:
      return filledColors;
  }
};

export default buttonVariantColors;
