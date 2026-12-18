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
import { css } from 'styled-components';
import type { DefaultTheme } from 'styled-components';

// Luma color tokens from Figma, by group, with their usage. Their colors are only defined in the Graylog theme
// (src/theme/sawmill/styled-components/utils/colors.ts, as theme.colors.<name>). The Tokens page reads them from there.

export type LumaToken = {
  name: string;
  usage: string;
};

export type LumaTokenGroup = {
  title: string;
  tokens: LumaToken[];
};

export const LUMA_TOKEN_GROUPS: LumaTokenGroup[] = [
  {
    title: 'Text',
    tokens: [
      { name: 'text.primary', usage: 'Default body and heading text.' },
      {
        name: 'text.secondary',
        usage: 'Supporting text: descriptions, help text, metadata, table headers.',
      },
      { name: 'text.disabled', usage: 'Text in disabled controls.' },
    ],
  },
  {
    title: 'Text Accents',
    tokens: [
      {
        name: 'textAccents.default',
        usage: 'Text on filled component backgrounds, e.g. a primary button.',
      },
      { name: 'textAccents.cyan', usage: 'Cyan text.' },
      { name: 'textAccents.gray', usage: 'Gray text.' },
      { name: 'textAccents.green', usage: 'Success text.' },
      { name: 'textAccents.red', usage: 'Danger and error text.' },
      { name: 'textAccents.blue', usage: 'Blue text, e.g. links.' },
      {
        name: 'textAccents.yellow',
        usage: 'Warning text, e.g. in warning alerts.',
      },
    ],
  },
  {
    title: 'Surfaces',
    tokens: [
      { name: 'surfaces.1', usage: 'Page background behind all content.' },
      {
        name: 'surfaces.2',
        usage: 'Containers on the page: panels, cards, tables and modals.',
      },
      {
        name: 'surfaces.3',
        usage: 'Inset areas within a container, e.g. a track or a well.',
      },
    ],
  },
  {
    title: 'Borders',
    tokens: [
      {
        name: 'border.1',
        usage: 'Default borders: input fields, tables, disabled outlined buttons, and the lines of the docs pages.',
      },
      {
        name: 'border.2',
        usage: 'Subtle borders: cards, menus, popovers, filled sections and dividers between items.',
      },
      {
        name: 'input.border',
        usage: 'Uses border.1. Border of input fields.',
      },
      {
        name: 'input.borderFocus',
        usage: 'Uses componentBackgrounds.filled.blue. Border of a focused field.',
      },
      {
        name: 'input.boxShadow',
        usage: 'The 3px focus ring outside the border, in the focus border color. No blur.',
      },
      {
        name: 'input.borderError',
        usage: 'Uses componentBackgrounds.filled.red. Border and message of a field with an error.',
      },
      {
        name: 'input.boxShadowError',
        usage: 'The 3px ring of a focused field with an error, in the error border color. No blur.',
      },
    ],
  },
  {
    title: 'Component Backgrounds: Filled',
    tokens: [
      {
        name: 'componentBackgrounds.filled.blue',
        usage: 'Primary actions and informational components.',
      },
      {
        name: 'componentBackgrounds.filled.gray',
        usage: 'Secondary actions and neutral components.',
      },
      {
        name: 'componentBackgrounds.filled.red',
        usage: 'Destructive actions and danger components.',
      },
      {
        name: 'componentBackgrounds.filled.disabled',
        usage: 'Disabled filled components.',
      },
    ],
  },
  {
    title: 'Component Backgrounds: Secondary',
    tokens: [
      {
        name: 'componentBackgrounds.secondary.cyan',
        usage: 'Tinted informational components.',
      },
      {
        name: 'componentBackgrounds.secondary.gray',
        usage: 'Tinted neutral components.',
      },
      {
        name: 'componentBackgrounds.secondary.red',
        usage: 'Tinted danger components.',
      },
      {
        name: 'componentBackgrounds.secondary.green',
        usage: 'Tinted success components, e.g. success alerts.',
      },
      {
        name: 'componentBackgrounds.secondary.yellow',
        usage: 'Tinted warning components, e.g. warning alerts.',
      },
      {
        name: 'componentBackgrounds.secondary.lightCyan',
        usage: 'Tinted info components, e.g. info alerts. The cyan of the info palette.',
      },
      {
        name: 'componentBackgrounds.secondary.disabled',
        usage: 'Disabled tinted components.',
      },
    ],
  },
  {
    title: 'Component Tokens',
    tokens: [
      {
        name: 'cards.background',
        usage: 'Uses surfaces.2. Card background.',
      },
      { name: 'cards.border', usage: 'Uses border.2. Card border.' },
      {
        name: 'misc.divider',
        usage: 'Uses border.2. Lines between content, e.g. between list items.',
      },
      {
        name: 'section.filled.background',
        usage: 'Uses surfaces.1. Background of a filled section.',
      },
      {
        name: 'section.filled.border',
        usage: 'Uses border.2. Border of a filled section.',
      },
      {
        name: 'segmentedControl.trackBackground',
        usage: 'Uses componentBackgrounds.secondary.gray in light mode. Track of a SegmentedControl.',
      },
    ],
  },
];

/** The `border.1` color for the current light/dark mode. Use for all borders in Storybook's layout. */
export const dividerColor = (theme: DefaultTheme) => theme.colors.border[1];

/** A 1px solid border in the `border.1` color. */
export const dividerBorder = (theme: DefaultTheme) => `1px solid ${dividerColor(theme)}`;

/**
 * The colors of the DataTable (theme.colors.table), for every table in the docs: the content background, a filled
 * header row and row dividers. Rows have no background of their own (table.row.background is transparent). Use it inside the styles of a table element.
 */
export const dataTableColors = (theme: DefaultTheme) => css`
  background-color: ${theme.colors.global.contentBackground};

  th,
  td {
    border-color: ${theme.colors.table.row.divider};
  }

  thead th,
  thead td {
    background-color: ${theme.colors.table.head.background};
  }
`;
