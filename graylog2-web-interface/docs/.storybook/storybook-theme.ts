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
import { createElement } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import { create } from 'storybook/theming';

import SawmillMantine from 'theme/sawmill/mantine/Sawmill';
import SawmillSC from 'theme/sawmill/styled-components/Sawmill';
import { Logo } from 'components/navigation/NavigationBrand';

// Mirrors the pure function calls inside useThemes, without the React hook wrappers.

const baseConfiguration = {
  brandTitle: 'Graylog Design System',
  // The logo always leads to the Overview page. Relative, so it also works where Storybook is hosted in a subfolder.
  brandUrl: './?path=/docs/overview--docs',
  brandTarget: '_self',

  appBorderRadius: 4,
  inputBorderRadius: 2,
};

// Storybook shows the logo as an image, so the Graylog logo is rendered in the text color.
const logoFor = (color: string) => {
  const svg = renderToStaticMarkup(createElement(Logo, { color }));

  return `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}`;
};

const colorsConfiguration = (colorScheme: 'light' | 'dark') => {
  const { colors, fonts } = SawmillSC(SawmillMantine({ colorScheme }));

  return {
    brandImage: logoFor(colors.text.primary),
    // Sidebar and toolbar use the page background; content areas stay on the content background.
    appBg: colors.global.background,
    appContentBg: colors.global.contentBackground,
    appPreviewBg: colors.global.contentBackground,
    // Border 1, like every border of the docs pages, see dividerColor in lumaTokens. Also used for the props tables.
    appBorderColor: colors.border[1],
    colorPrimary: colors.brand.primary,

    textColor: colors.text.primary,
    textInverseColor: colors.global.textAlt,
    fontBase: fonts.family.body,
    fontCode: fonts.family.monospace,

    barBg: colors.global.background,
    barTextColor: colors.text.primary,

    inputBg: colors.input.background,
    inputBorder: colors.input.border,
    inputTextColor: colors.input.color,
  };
};

export const lightTheme = create({ base: 'light', ...baseConfiguration, ...colorsConfiguration('light') });
export const darkTheme = create({ base: 'dark', ...baseConfiguration, ...colorsConfiguration('dark') });
