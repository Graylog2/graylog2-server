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
import styled, { css } from 'styled-components';

import { HexValue, StoryContainer } from './shared';
import { PALETTES } from './colorPalette';
import type { PaletteKey } from './colorPalette';
import { dividerBorder } from './lumaTokens';

// A bordered card around each section of the page. The MDX puts the section's heading, intro and palettes inside it.
export const ColorSection = styled.section(
  ({ theme }) => css`
    margin-top: ${theme.spacings.xl};
    padding: ${theme.spacings.lg};
    border: ${dividerBorder(theme)};
    border-radius: var(--mantine-radius-md);

    > :first-child {
      margin-top: 0;
    }

    > :last-child {
      margin-bottom: 0;
    }

    /* Like the section titles of the page, see .storybook/DocsContainer.tsx: no divider line. */
    &&& > h2 {
      padding-bottom: 0;
      border-bottom: none;
    }
  `,
);

// The swatches of a palette fill the width in one row, without gaps or rounded corners.
const SwatchRow = styled.div`
  display: flex;
`;

// The number (or name) of a swatch is black or white, whichever is more readable on the color.
const SwatchTile = styled.div<{ $color: string }>`
  display: flex;
  align-items: flex-end;
  height: 56px;
  padding: ${({ theme }) => theme.spacings.xs};
  border: ${({ theme }) => dividerBorder(theme)};
  background-color: ${({ $color }) => $color};
  color: ${({ $color, theme }) => theme.utils.readableColor($color)};
  font-size: ${({ theme }) => theme.fonts.size.small};
  font-weight: 700;
`;

// Each swatch has a border in the divider color, so light swatches stand out from the page. Neighboring swatches
// share one border line.
const SwatchColumn = styled.div`
  flex: 1 1 0;
  min-width: 0;

  &:not(:first-child) ${SwatchTile} {
    border-left: none;
  }
`;

const SwatchLabel = styled.span`
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
`;

const SwatchHex = styled(HexValue)`
  margin-top: ${({ theme }) => theme.spacings.xxs};
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
`;

export const PaletteDoc = ({ palette }: { palette: PaletteKey }) => (
  <StoryContainer>
    <SwatchRow>
      {PALETTES[palette].swatches.map((swatch) => (
        <SwatchColumn key={swatch.label}>
          <SwatchTile $color={swatch.hex}>
            <SwatchLabel title={swatch.label}>{swatch.label}</SwatchLabel>
          </SwatchTile>
          <SwatchHex>{swatch.hex}</SwatchHex>
        </SwatchColumn>
      ))}
    </SwatchRow>
  </StoryContainer>
);
