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
import type { DefaultTheme } from 'styled-components';
import { css } from 'styled-components';

import { HOVER_TRANSITION } from 'theme/constants';

import { BUTTON_HEIGHTS, BUTTON_ICON_SIZES } from '../Button';
import buttonVariantColors from '../buttonVariantColors';

// Menu items look like a tertiary button (outlined) of the MENU_ITEM_SIZE size, without the border:
// same height, padding, font, colors, hover background and corner radius. Gray by default, red for destructive items,
// see DeleteMenuItem.
export const MENU_ITEM_SIZE = 'sm';
// Button padding per size, see stylesForSize in Button.
const PADDINGS = { sm: '5px 10px', md: '6px 12px' } as const;
export const MENU_ITEM_ICON_SIZE = BUTTON_ICON_SIZES[MENU_ITEM_SIZE];

// Text and hover background of the outlined button of a style.
export const menuItemColors = (theme: DefaultTheme, style: 'default' | 'danger') => {
  const { text, hoverBackground } = buttonVariantColors(theme.colors, style, 'outlined');

  return { text, hoverBackground };
};

const menuItemStyles = (theme: DefaultTheme) => {
  const { text, hoverBackground } = menuItemColors(theme, 'default');

  // `&&` wins over Mantine's menu item styles.
  return css`
    && {
      height: ${BUTTON_HEIGHTS[MENU_ITEM_SIZE]};
      padding: ${PADDINGS[MENU_ITEM_SIZE]};
      border-radius: var(--mantine-radius-xxs);
      font-family: var(--mantine-font-family); /* Same font as buttons, also inside the navigation bar. */
      font-size: var(--mantine-font-size-${MENU_ITEM_SIZE});
      font-weight: 400;
      line-height: 1;
      white-space: nowrap;
      color: ${text};
      background-color: transparent;
      transition:
        background-color ${HOVER_TRANSITION},
        color ${HOVER_TRANSITION};
    }

    &&:where(:hover, :focus, [data-hovered]):not(:disabled, [data-disabled]) {
      color: ${text};
      background-color: ${hoverBackground};
      text-decoration: none;
    }

    &&:disabled,
    &&[data-disabled] {
      color: ${theme.colors.text.disabled};
      background-color: transparent;
      opacity: 1;
    }
  `;
};

export default menuItemStyles;
