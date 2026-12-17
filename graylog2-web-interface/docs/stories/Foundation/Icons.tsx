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

import { Icon } from 'components/common';
import type { IconName, SizeProp } from 'components/common/Icon/types';
import ICONS from 'components/common/Icon/icons';
import { ICON_SCALE, ICON_SCALE_SECONDARY } from 'components/common/Icon/sizes';

import { StoryContainer, Token } from './shared';
import SpecGrid, { SpecCard, SpecPreview } from './SpecGrid';

// Icons the product still uses but that aren't part of the icon set anymore. They stay in `icons.ts` until the
// product stops using them, but aren't shown here, so nobody picks them for new work.
const ICONS_NOT_IN_SET: Array<IconName> = ['add_circle'];

const ICON_NAMES = (Object.keys(ICONS) as Array<IconName>).filter((name) => !ICONS_NOT_IN_SET.includes(name));

const ROOT_FONT_SIZE = 16;
const toSizeRows = (scale: Record<string, string>) =>
  (Object.entries(scale) as Array<[SizeProp, string]>).map(([size, value]) => ({
    size,
    rem: parseFloat(value),
  }));

const ICON_SIZE_ROWS = toSizeRows(ICON_SCALE);
const SECONDARY_ICON_SIZE_ROWS = toSizeRows(ICON_SCALE_SECONDARY);
const SECONDARY_PREVIEW_HEIGHT = Math.max(...SECONDARY_ICON_SIZE_ROWS.map(({ rem }) => rem * ROOT_FONT_SIZE)) + 24;

const IconSample = styled(Icon)(
  ({ theme }) => css`
    font-size: 24px;
    color: ${theme.colors.text.primary};
  `,
);

export const IconsDoc = () => (
  <StoryContainer>
    <SpecGrid>
      {ICON_NAMES.map((name) => (
        <SpecCard
          key={name}
          label={<Token>{name}</Token>}
          preview={
            <SpecPreview $centered $height={48}>
              <IconSample size="md" name={name} />
            </SpecPreview>
          }
        />
      ))}
    </SpecGrid>
  </StoryContainer>
);

const SizePreview = styled(SpecPreview)(
  ({ theme }) => css`
    color: ${theme.colors.text.primary};
  `,
);

export const IconSizesDoc = () => (
  <StoryContainer>
    <SpecGrid>
      {ICON_SIZE_ROWS.map(({ size, rem }) => (
        <SpecCard
          key={size}
          label={<Token>{size === 'xl' ? `${size} (default)` : size}</Token>}
          preview={
            <SizePreview $centered $height={48}>
              <Icon name="circle" type="regular" size={size} />
            </SizePreview>
          }
          title={`${rem * ROOT_FONT_SIZE} px`}
          meta={`${rem} rem`}
        />
      ))}
    </SpecGrid>
  </StoryContainer>
);

export const SecondaryIconSizesDoc = () => (
  <StoryContainer>
    <SpecGrid>
      {SECONDARY_ICON_SIZE_ROWS.map(({ size, rem }) => (
        <SpecCard
          key={size}
          label={<Token>{size}</Token>}
          preview={
            <SizePreview $centered $height={SECONDARY_PREVIEW_HEIGHT}>
              <Icon name="circle" type="regular" size={size} />
            </SizePreview>
          }
          title={`${rem * ROOT_FONT_SIZE} px`}
          meta={`${rem} rem`}
        />
      ))}
    </SpecGrid>
  </StoryContainer>
);
