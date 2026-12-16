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
import type { IconName } from 'components/common/Icon/types';
import ICONS from 'components/common/Icon/icons';

import { StoryContainer, Token } from './shared';
import SpecGrid, { SpecCard, SpecPreview } from './SpecGrid';

const ICON_NAMES = Object.keys(ICONS) as Array<IconName>;

// Icon sizes of the design system. 1rem is 16px.
const ICON_SIZES: Array<{ size: string; rem: number }> = [
  { size: 'xs', rem: 0.875 },
  { size: 'sm', rem: 1 },
  { size: 'md', rem: 1.125 },
  { size: 'lg', rem: 1.25 },
  { size: 'xl', rem: 1.5 },
];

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
              <IconSample name={name} />
            </SpecPreview>
          }
          meta={ICONS[name]}
        />
      ))}
    </SpecGrid>
  </StoryContainer>
);

export const IconSizesDoc = () => (
  <StoryContainer>
    <SpecGrid>
      {ICON_SIZES.map(({ size, rem }) => (
        <SpecCard
          key={size}
          label={<Token>{size}</Token>}
          preview={
            <SpecPreview $centered $height={48}>
              <IconSample name="circle" type="regular" style={{ fontSize: `${rem}rem` }} />
            </SpecPreview>
          }
          title={`${rem * 16} px`}
          meta={`${rem} rem`}
        />
      ))}
    </SpecGrid>
  </StoryContainer>
);
