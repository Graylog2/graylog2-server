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

import { opacify } from 'theme/sawmill/utils';

import { paletteHex } from './colorPalette';

// Luma color tokens from Figma. Each token points to a Luma palette color, optionally with an opacity,
// separately for light and dark mode. The tokens are in the Graylog theme as theme.colors.<name>
// (src/theme/sawmill/styled-components/utils/colors.ts). The Tokens page shows the theme values and flags
// any token whose theme value no longer matches the palette color defined here.

/** A Luma palette color, e.g. { palette: 'Gray', shade: '2', opacity: 0.6 }. Common colors have no palette. */
export type PaletteRef = { palette?: string; shade: string; opacity?: number };

export type LumaToken = {
  name: string;
  light: PaletteRef;
  dark: PaletteRef;
  usage: string;
};

export type LumaTokenGroup = {
  title: string;
  tokens: LumaToken[];
};

export const gray = (shade: string, opacity?: number): PaletteRef => ({ palette: 'Gray', shade, opacity });
export const blue = (shade: string, opacity?: number): PaletteRef => ({ palette: 'Blue', shade, opacity });
export const cyan = (shade: string, opacity?: number): PaletteRef => ({ palette: 'Cyan', shade, opacity });
export const green = (shade: string, opacity?: number): PaletteRef => ({ palette: 'Green', shade, opacity });
export const red = (shade: string, opacity?: number): PaletteRef => ({ palette: 'Red', shade, opacity });
export const yellow = (shade: string, opacity?: number): PaletteRef => ({ palette: 'Yellow', shade, opacity });
export const white = (opacity?: number): PaletteRef => ({ shade: 'White', opacity });

export const LUMA_TOKEN_GROUPS: LumaTokenGroup[] = [
  {
    title: 'Text',
    tokens: [
      { name: 'text.primary', light: gray('8'), dark: white(), usage: 'Default body and heading text.' },
      {
        name: 'text.secondary',
        light: gray('8', 0.75),
        dark: white(0.7),
        usage: 'Supporting text: descriptions, help text, metadata, table headers.',
      },
      { name: 'text.disabled', light: gray('8', 0.3), dark: white(0.4), usage: 'Text in disabled controls.' },
    ],
  },
  {
    title: 'Text Accents',
    tokens: [
      {
        name: 'textAccents.default',
        light: white(),
        dark: white(),
        usage: 'Text on filled component backgrounds, e.g. a primary button.',
      },
      { name: 'textAccents.cyan', light: cyan('8'), dark: cyan('4'), usage: 'Cyan text.' },
      { name: 'textAccents.gray', light: gray('8'), dark: white(), usage: 'Gray text.' },
      { name: 'textAccents.green', light: green('9'), dark: green('4'), usage: 'Success text.' },
      { name: 'textAccents.red', light: red('7'), dark: red('3'), usage: 'Danger and error text.' },
      { name: 'textAccents.blue', light: blue('7'), dark: blue('2'), usage: 'Blue text, e.g. links.' },
      {
        name: 'textAccents.yellow',
        light: yellow('8'),
        dark: yellow('4'),
        usage: 'Warning text, e.g. in warning alerts.',
      },
    ],
  },
  {
    title: 'Surfaces',
    tokens: [
      { name: 'surfaces.1', light: gray('0'), dark: gray('8'), usage: 'Page background behind all content.' },
      {
        name: 'surfaces.2',
        light: white(),
        dark: gray('6'),
        usage: 'Containers on the page: panels, cards, tables and modals.',
      },
      {
        name: 'surfaces.3',
        light: gray('2', 0.2),
        dark: gray('9', 0.4),
        usage: 'Inset areas within a container, e.g. a track or a well.',
      },
    ],
  },
  {
    title: 'Borders',
    tokens: [
      {
        name: 'border.1',
        light: gray('2', 0.45),
        dark: gray('3', 0.5),
        usage: 'Default borders: input fields, tables, disabled outlined buttons, and the lines of the docs pages.',
      },
      {
        name: 'border.2',
        light: gray('2', 0.25),
        dark: gray('3', 0.25),
        usage: 'Subtle borders: cards, menus, popovers, filled sections and dividers between items.',
      },
    ],
  },
  {
    title: 'Component Backgrounds: Filled',
    tokens: [
      {
        name: 'componentBackgrounds.filled.blue',
        light: blue('5'),
        dark: blue('4'),
        usage: 'Primary actions and informational components.',
      },
      {
        name: 'componentBackgrounds.filled.gray',
        light: gray('3'),
        dark: gray('3'),
        usage: 'Secondary actions and neutral components.',
      },
      {
        name: 'componentBackgrounds.filled.red',
        light: red('6'),
        dark: red('5'),
        usage: 'Destructive actions and danger components.',
      },
      {
        name: 'componentBackgrounds.filled.disabled',
        light: gray('5', 0.1),
        dark: gray('2', 0.1),
        usage: 'Disabled filled components.',
      },
    ],
  },
  {
    title: 'Component Backgrounds: Secondary',
    tokens: [
      {
        name: 'componentBackgrounds.secondary.cyan',
        light: blue('5', 0.1),
        dark: blue('4', 0.2),
        usage: 'Tinted informational components.',
      },
      {
        name: 'componentBackgrounds.secondary.gray',
        light: gray('5', 0.1),
        dark: gray('2', 0.2),
        usage: 'Tinted neutral components.',
      },
      {
        name: 'componentBackgrounds.secondary.red',
        light: red('6', 0.1),
        dark: red('5', 0.2),
        usage: 'Tinted danger components.',
      },
      {
        name: 'componentBackgrounds.secondary.green',
        light: green('6', 0.1),
        dark: green('5', 0.2),
        usage: 'Tinted success components, e.g. success alerts.',
      },
      {
        name: 'componentBackgrounds.secondary.yellow',
        light: yellow('5', 0.1),
        dark: yellow('5', 0.2),
        usage: 'Tinted warning components, e.g. warning alerts.',
      },
      {
        name: 'componentBackgrounds.secondary.lightCyan',
        light: cyan('5', 0.1),
        dark: cyan('4', 0.2),
        usage: 'Tinted info components, e.g. info alerts. The cyan of the info palette.',
      },
      {
        name: 'componentBackgrounds.secondary.disabled',
        light: gray('2', 0.2),
        dark: gray('2', 0.1),
        usage: 'Disabled tinted components.',
      },
    ],
  },
  {
    title: 'Component Tokens',
    tokens: [
      {
        name: 'cards.background',
        light: white(),
        dark: gray('6'),
        usage: 'Uses surfaces.2. Card background.',
      },
      { name: 'cards.border', light: gray('2', 0.25), dark: gray('3', 0.25), usage: 'Uses border.2. Card border.' },
      {
        name: 'misc.divider',
        light: gray('2', 0.25),
        dark: gray('3', 0.25),
        usage: 'Uses border.2. Lines between content, e.g. between list items.',
      },
      {
        name: 'section.filled.background',
        light: gray('0'),
        dark: gray('8'),
        usage: 'Uses surfaces.1. Background of a filled section.',
      },
      {
        name: 'section.filled.border',
        light: gray('2', 0.25),
        dark: gray('3', 0.25),
        usage: 'Uses border.2. Border of a filled section.',
      },
    ],
  },
];

/** The hex value of a palette reference, including its opacity, e.g. '#C1C7DC99'. */
export const tokenHex = ({ palette, shade, opacity }: PaletteRef) => {
  const hex = paletteHex(palette, shade);

  if (!hex) return undefined;

  return opacity === undefined ? hex : opacify(hex, opacity);
};

/** The palette name of a reference as shown in Figma, e.g. 'Gray/2'. */
export const paletteLabel = ({ palette, shade }: PaletteRef) => (palette ? `${palette}/${shade}` : shade);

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
