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
import styled from 'styled-components';

import { COLOR_SCHEME_DARK, COLOR_SCHEME_LIGHT } from 'theme/sawmill';
import SawmillMantine from 'theme/sawmill/mantine/Sawmill';
import SawmillSC from 'theme/sawmill/styled-components/Sawmill';

import { FoundationTable, StoryContainer, Token } from './shared';
import { PALETTE_NAMES } from './colorPalette';
import { LUMA_TOKEN_GROUPS, dividerColor } from './lumaTokens';
import type { LumaToken } from './lumaTokens';

// The tokens and their usage are listed in lumaTokens.ts. Their colors are only defined in the Graylog theme: this
// file reads them from it and works out the Luma palette color and opacity, so the docs never repeat a color.

const buildColors = (scheme: typeof COLOR_SCHEME_LIGHT | typeof COLOR_SCHEME_DARK) =>
  SawmillSC(SawmillMantine({ colorScheme: scheme })).colors;

type ThemeColors = ReturnType<typeof buildColors>;
type Mode = 'light' | 'dark';

const THEME_COLORS: Record<Mode, ThemeColors> = {
  light: buildColors(COLOR_SCHEME_LIGHT),
  dark: buildColors(COLOR_SCHEME_DARK),
};

// Ring tokens hold a whole box-shadow, e.g. '0 0 0 3px #1877ef33'. The docs show its color.
const shadowColor = (value: unknown) =>
  typeof value === 'string' && value.includes(' ') ? value.split(' ').find((part) => part.startsWith('#')) : value;

/** The value of a token in the theme, e.g. themeColor('border.1', 'light'). */
const themeColor = (name: string, mode: Mode): string | undefined =>
  shadowColor(
    name.split('.').reduce<any>((value, key) => (value == null ? undefined : value[key]), THEME_COLORS[mode]),
  ) as string | undefined;

// The token as used in code, e.g. theme.colors.text.primary or theme.colors.surfaces[1].
const codeName = (name: string) =>
  `theme.colors${name
    .split('.')
    .map((key) => (/^\d+$/.test(key) ? `[${key}]` : `.${key}`))
    .join('')}`;

type PaletteColor = { name: string; opacity?: number };

/**
 * The Luma palette color of a theme value, e.g. '#c1c7dc73' -> Gray/2 at 45%. 8-digit hex values are a palette color
 * plus opacity. Undefined if the value isn't a palette color.
 */
const paletteColor = (value: string | undefined): PaletteColor | undefined => {
  if (!value?.startsWith('#')) return undefined;

  let hex = value.toUpperCase();

  if (hex.length === 4) hex = `#${hex[1]}${hex[1]}${hex[2]}${hex[2]}${hex[3]}${hex[3]}`;

  const name = PALETTE_NAMES[hex.slice(0, 7)];

  if (!name) return undefined;
  if (hex.length === 9) return { name, opacity: Math.round((parseInt(hex.slice(7), 16) / 255) * 100) };

  return { name };
};

// ─── Layout ────────────────────────────────────────────────────────────────

const ValueCell = styled.div`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacings.xs};
`;

// Checkerboard behind the swatch so semi-transparent colors are visible.
const SwatchChip = styled.div<{ $color: string }>`
  flex-shrink: 0;
  width: 56px;
  height: 56px;
  border-radius: 4px;
  border: 1px solid ${({ theme }) => dividerColor(theme)};
  background:
    linear-gradient(${({ $color }) => $color}, ${({ $color }) => $color}),
    repeating-conic-gradient(#ccc 0% 25%, #fff 0% 50%) 0 0 / 8px 8px;
`;

const PaletteName = styled.span`
  display: block;
  font-size: ${({ theme }) => theme.fonts.size.small};
`;

const Opacity = styled.span`
  margin-left: ${({ theme }) => theme.spacings.xxs};
  color: ${({ theme }) => theme.colors.text.secondary};
`;

const Warning = styled.span`
  display: block;
  font-size: 11px;
  color: ${({ theme }) => theme.colors.textAccents.red};
`;

const ColorValue = ({ value }: { value: string | undefined }) => {
  const palette = paletteColor(value);

  return (
    <ValueCell>
      <SwatchChip $color={value ?? 'transparent'} />
      <div>
        {palette && (
          <PaletteName>
            {palette.name}
            {palette.opacity !== undefined && <Opacity>{palette.opacity}%</Opacity>}
          </PaletteName>
        )}
        {value && !palette && <PaletteName>{value}</PaletteName>}
        {value && !palette && <Warning>Not a Luma palette color</Warning>}
        {!value && <Warning>Not in the theme</Warning>}
      </div>
    </ValueCell>
  );
};

type TokenTableProps = { tokens: LumaToken[] };

/** A table of color tokens: Light, Dark, Token, Usage. Used by the Tokens page and by component pages. */
export const TokenTable = ({ tokens }: TokenTableProps) => (
  <FoundationTable
    columns={[
      {
        header: 'Light',
        width: '170px',
        render: (token: LumaToken) => <ColorValue value={themeColor(token.name, 'light')} />,
      },
      {
        header: 'Dark',
        width: '170px',
        render: (token: LumaToken) => <ColorValue value={themeColor(token.name, 'dark')} />,
      },
      {
        header: 'Token',
        width: '300px',
        render: (token: LumaToken) => <Token>{codeName(token.name)}</Token>,
      },
      { header: 'Usage', render: (token: LumaToken) => token.usage },
    ]}
    rows={tokens}
    keyBy={(token) => token.name}
    striped
  />
);

type TokenGroupDocProps = { group: string };

/** The tokens of one group of lumaTokens.ts, by its title. The page puts the heading and intro in the MDX. */
export const TokenGroupDoc = ({ group }: TokenGroupDocProps) => (
  <StoryContainer>
    <TokenTable tokens={LUMA_TOKEN_GROUPS.find(({ title }) => title === group)?.tokens ?? []} />
  </StoryContainer>
);

const describeColor = (name: string, mode: Mode) => {
  const value = themeColor(name, mode);
  const palette = paletteColor(value);

  if (!palette) return value ?? 'not in the theme';

  const label = palette.name.replace('/', ' ');

  return palette.opacity === undefined ? label : `${label} at ${palette.opacity}%`;
};

/**
 * The colors of a token in running text, read from the theme, e.g. <TokenColors token="border.1" /> renders
 * "Gray 2 at 45% in light mode, Gray 3 at 50% in dark mode".
 */
export const TokenColors = ({ token }: { token: string }) => (
  <>
    {describeColor(token, 'light')} in light mode, {describeColor(token, 'dark')} in dark mode
  </>
);
