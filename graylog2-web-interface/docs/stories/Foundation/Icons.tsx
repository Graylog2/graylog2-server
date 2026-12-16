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
import ICON_SIZES, { DEFAULT_ICON_SIZE } from 'components/common/Icon/sizes';

import { StoryContainer, Token } from './shared';
import SpecGrid, { SpecCard, SpecPreview } from './SpecGrid';

const ICON_NAMES = Object.keys(ICONS) as Array<IconName>;

const ICON_SIZE_ROWS: Array<{ size: SizeProp | undefined; value: string }> = [
  { size: undefined, value: DEFAULT_ICON_SIZE },
  ...(Object.entries(ICON_SIZES) as Array<[SizeProp, string]>).map(([size, value]) => ({ size, value })),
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

// The sizes are relative to the surrounding text, so the previews sit in body text.
const SizePreview = styled(SpecPreview)(
  ({ theme }) => css`
    font-size: ${theme.fonts.size.body};
    color: ${theme.colors.text.primary};
  `,
);

export const IconSizesDoc = () => (
  <StoryContainer>
    <SpecGrid>
      {ICON_SIZE_ROWS.map(({ size, value }) => (
        <SpecCard
          key={size ?? 'default'}
          label={<Token>{size ? `size="${size}"` : 'no size'}</Token>}
          preview={
            <SizePreview $centered $height={48}>
              <Icon name="circle" type="regular" size={size} />
            </SizePreview>
          }
          meta={value}
        />
      ))}
    </SpecGrid>
  </StoryContainer>
);
