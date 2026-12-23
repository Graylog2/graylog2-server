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
import React from 'react';
import { DocsContainer as BaseDocsContainer } from '@storybook/addon-docs/blocks';
import type { DocsContainerProps } from '@storybook/addon-docs/blocks';
import { createGlobalStyle, css } from 'styled-components';

import { COLOR_SCHEME_DARK } from 'theme/sawmill';
import { ICON_FONT_FAMILY } from 'components/common/Icon';
import GraylogThemeProvider from 'theme/GraylogThemeProvider';
import GlobalThemeStyles from 'theme/GlobalThemeStyles';

import { darkTheme, lightTheme } from './storybook-theme';
import { colorSchemeFromChannel } from './colorScheme';

import { dataTableColors, dividerBorder, dividerColor } from '../stories/Foundation/lumaTokens';

const DocsOverride = createGlobalStyle(
  ({ theme }) => css`
    p:not(.sb-anchor):not(.sb-unstyled),
    li:not(.sb-unstyled) {
      font-size: 1rem;
    }

    /* Section headers: H2 without a divider line. Only the headings of the page itself (direct children), not
       headings inside examples, e.g. modal titles. */
    .sbdocs.sbdocs-content > h2 {
      padding-bottom: 0;
      border-bottom: none;
    }

    /* Page titles */
    .sbdocs.sbdocs-content > h1 {
      font-size: ${theme.fonts.size.huge};
      font-weight: 400;
    }

    /* Space between sections on docs pages */
    .sbdocs.sbdocs-content > h2 {
      margin-top: ${theme.spacings.xl};
    }

    .sbdocs.sbdocs-content > h2:first-child {
      margin-top: 0;
    }

    /* Example canvas: no background or shadow, just a divider-colored border around the examples */
    .sbdocs.sbdocs-preview {
      background-color: transparent;
      border: ${dividerBorder(theme)};
      box-shadow: none;
    }

    .docs-story {
      background-color: transparent;
    }

    /* Inline code and the type chips of the props tables use border 1, like every other border in the docs. */
    .sbdocs.sbdocs code,
    .sbdocs.sbdocs .docblock-argstable span {
      border-color: ${dividerColor(theme)};
    }

    /* Storybook's props tables and Markdown tables use the DataTable colors too, like every table in the docs. */
    .sbdocs.sbdocs table:not(.docs-story table) {
      ${dataTableColors(theme)}
    }

    /* The props and playground tables have no header fill. */
    .sbdocs.sbdocs table.docblock-argstable thead,
    .sbdocs.sbdocs table.docblock-argstable thead tr,
    .sbdocs.sbdocs table.docblock-argstable thead tr th {
      background-color: transparent;
    }

    .sbdocs.sbdocs .docblock-argstable tbody {
      box-shadow: 0 0 0 1px ${theme.colors.table.row.divider};
    }

    .sbdocs.sbdocs .docblock-argstable tbody tr,
    .sbdocs.sbdocs .docblock-argstable tbody td {
      background-color: ${theme.colors.global.contentBackground};
    }

    .sbdocs.sbdocs .docblock-argstable tbody tr:not(:first-child) {
      border-top-color: ${theme.colors.table.row.divider};
    }

    /* Storybook's DocsContent :where(span) rule sets its own font on every span in the page text, icons included. */
    .sbdocs .material-symbols-rounded {
      font-family: '${ICON_FONT_FAMILY}';
    }

    /* Storybook's DocsContent :where(a) rule resets margin to 0, overriding OcticonAnchor's margin-left: -24px in dark mode */
    h1 a[aria-hidden='true'],
    h2 a[aria-hidden='true'],
    h3 a[aria-hidden='true'],
    h4 a[aria-hidden='true'],
    h5 a[aria-hidden='true'],
    h6 a[aria-hidden='true'] {
      margin-left: -24px;
    }
  `,
);

export const DocsContainer = (props: DocsContainerProps) => {
  const colorScheme = colorSchemeFromChannel(props.context.channel);

  return (
    <GraylogThemeProvider initialThemeModeOverride={colorScheme} key={colorScheme} userIsLoggedIn>
      <GlobalThemeStyles />
      <DocsOverride />
      <BaseDocsContainer {...props} theme={colorScheme === COLOR_SCHEME_DARK ? darkTheme : lightTheme} />
    </GraylogThemeProvider>
  );
};
