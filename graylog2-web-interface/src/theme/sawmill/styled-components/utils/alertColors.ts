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
import type { MantineColors } from '../../mantine/types';
import { VARIANT_NAMES } from '../../THEME_BASE';
import type { AlertColors, StyledComponentsTheme } from '../types';

type SecondaryBackgrounds = StyledComponentsTheme['colors']['componentBackgrounds']['secondary'];
type TextAccents = StyledComponentsTheme['colors']['textAccents'];

// Alerts use the secondary component backgrounds and the text accents of their status.
const alertStyles = (backgrounds: SecondaryBackgrounds, texts: TextAccents) => ({
  info: { background: backgrounds.lightCyan, text: texts.cyan },
  success: { background: backgrounds.green, text: texts.green },
  warning: { background: backgrounds.yellow, text: texts.yellow },
  danger: { background: backgrounds.red, text: texts.red },
  primary: { background: backgrounds.cyan, text: texts.blue },
  default: { background: backgrounds.gray, text: texts.gray },
  gray: { background: backgrounds.gray, text: texts.gray },
});

const alertColors = (
  colors: MantineColors,
  isLightTheme: boolean,
  backgrounds: SecondaryBackgrounds,
  texts: TextAccents,
  defaultBorder: string,
) => {
  const styles = alertStyles(backgrounds, texts);
  // The default alert has the default border, the others a border in their status color.
  const borderColor = (variantName: (typeof VARIANT_NAMES)[number]) => {
    if (variantName === 'default') {
      return defaultBorder;
    }

    return isLightTheme ? colors[variantName][2] : colors[variantName][8];
  };

  return Object.fromEntries(
    VARIANT_NAMES.map((variantName) => [
      variantName,
      {
        ...styles[variantName],
        border: borderColor(variantName),
      },
    ]),
  ) as AlertColors;
};

export default alertColors;
