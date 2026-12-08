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
import { LUMA_TOKEN_GROUPS, dividerColor, paletteLabel, tokenHex } from './lumaTokens';
import type { LumaToken, PaletteRef } from './lumaTokens';

// The tokens are defined in lumaTokens.ts. Edit the groups there to add, remove or change tokens.
// The hex values are read from the real Graylog theme, so the page shows what the app uses.

const buildColors = (scheme: typeof COLOR_SCHEME_LIGHT | typeof COLOR_SCHEME_DARK) =>
  SawmillSC(SawmillMantine({ colorScheme: scheme })).colors;

type ThemeColors = ReturnType<typeof buildColors>;

const THEME_COLORS = { light: buildColors(COLOR_SCHEME_LIGHT), dark: buildColors(COLOR_SCHEME_DARK) };

// Ring tokens hold a whole box-shadow, e.g. '0 0 0 3px #1877ef33'. The page shows and compares its color.
const shadowColor = (value: unknown) =>
  typeof value === 'string' && value.includes(' ') ? value.split(' ').find((part) => part.startsWith('#')) : value;

const lookup = (colors: ThemeColors, name: string): string | undefined =>
  shadowColor(name.split('.').reduce<any>((value, key) => (value == null ? undefined : value[key]), colors)) as
    | string
    | undefined;

// The token as used in code, e.g. theme.colors.text.primary or theme.colors.surfaces[1].
const codeName = (name: string) =>
  `theme.colors${name
    .split('.')
    .map((key) => (/^\d+$/.test(key) ? `[${key}]` : `.${key}`))
    .join('')}`;

// Compares hex values case-insensitively, e.g. '#c1c7dc99' and '#C1C7DC99', and '#fff' and '#FFFFFF'.
const normalizeHex = (hex: string | undefined) => {
  if (!hex) return undefined;
  const value = hex.toUpperCase();

  return value.length === 4 ? `#${value[1]}${value[1]}${value[2]}${value[2]}${value[3]}${value[3]}` : value;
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

const Mismatch = styled.span`
  display: block;
  font-size: 11px;
  color: ${({ theme }) => theme.colors.textAccents.red};
`;

const ColorValue = ({ value, themeHex }: { value: PaletteRef; themeHex: string | undefined }) => {
  const specHex = tokenHex(value);
  const hex = themeHex ?? specHex;
  const matches = normalizeHex(themeHex) === normalizeHex(specHex);

  return (
    <ValueCell>
      <SwatchChip $color={hex ?? 'transparent'} />
      <div>
        <PaletteName>
          {paletteLabel(value)}
          {value.opacity !== undefined && <Opacity>{Math.round(value.opacity * 100)}%</Opacity>}
        </PaletteName>
        {!hex && <Mismatch>Not in Luma palette</Mismatch>}
        {!matches && <Mismatch>{themeHex ? `Theme differs, design: ${specHex}` : 'Not in the theme'}</Mismatch>}
      </div>
    </ValueCell>
  );
};

type TokenTableProps = { tokens: LumaToken[] };

/** A table of color tokens: Light, Dark, Token, Usage. Used by the Tokens page and by component pages. */
export const TokenTable = ({ tokens }: TokenTableProps) => {
  const { light, dark } = THEME_COLORS;

  return (
    <FoundationTable
      columns={[
        {
          header: 'Light',
          width: '170px',
          render: (token: LumaToken) => <ColorValue value={token.light} themeHex={lookup(light, token.name)} />,
        },
        {
          header: 'Dark',
          width: '170px',
          render: (token: LumaToken) => <ColorValue value={token.dark} themeHex={lookup(dark, token.name)} />,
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
};

type TokenGroupDocProps = { group: string };

/** The tokens of one group of lumaTokens.ts, by its title. The page puts the heading and intro in the MDX. */
export const TokenGroupDoc = ({ group }: TokenGroupDocProps) => (
  <StoryContainer>
    <TokenTable tokens={LUMA_TOKEN_GROUPS.find(({ title }) => title === group)?.tokens ?? []} />
  </StoryContainer>
);
