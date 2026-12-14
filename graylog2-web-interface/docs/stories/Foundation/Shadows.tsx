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

import { StoryContainer, Token } from './shared';
import SpecGrid, { SpecCard, SpecPreview } from './SpecGrid';

// ─── Shadows ───────────────────────────────────────────────────────────────
// Light mode uses Mantine's default shadow scale. Dark mode uses the same shapes with a higher opacity,
// so the shadows stay visible on dark surfaces (src/theme/sawmill/mantine/utils/shadows.ts).
// Use the CSS variable. Mantine components with a shadow prop (e.g. <Card shadow="sm">) apply the same variable.

type ShadowKey = 'xs' | 'sm' | 'md' | 'lg' | 'xl';

const SHADOWS: Array<{ key: ShadowKey; level: number; usage: string }> = [
  {
    key: 'xs',
    level: 1,
    usage: 'Subtle lift for small elements that sit on the page, such as a raised segment or a hovered row.',
  },
  {
    key: 'sm',
    level: 2,
    usage: 'Cards and other containers that sit on the page background. Used by the Card component.',
  },
  { key: 'md', level: 3, usage: 'Menus, dropdowns and popovers that open on top of the page.' },
  { key: 'lg', level: 4, usage: 'Floating panels that stay open over the content, such as drawers and notifications.' },
  { key: 'xl', level: 5, usage: 'Modals and other elements that sit above everything else on the page.' },
];

const cssVariable = (key: ShadowKey) => `--mantine-shadow-${key}`;

// The shadow needs room around the sample.
const ShadowPreview = styled(SpecPreview)`
  justify-content: center;
`;

const ShadowSample = styled.div<{ $shadow: ShadowKey }>(
  ({ theme, $shadow }) => css`
    width: 72px;
    height: 72px;
    border-radius: var(--mantine-radius-md);
    background-color: ${theme.colors.surfaces[2]};
    box-shadow: var(${cssVariable($shadow)});
  `,
);

export const ShadowsDoc = () => (
  <StoryContainer>
    <SpecGrid>
      {SHADOWS.map(({ key, level, usage }) => (
        <SpecCard
          key={key}
          label={<Token>{`shadow="${key}"`}</Token>}
          preview={
            <ShadowPreview $centered $height={136}>
              <ShadowSample $shadow={key} />
            </ShadowPreview>
          }
          title={`Elevation ${level}`}
          meta={`var(${cssVariable(key)})`}>
          {usage}
        </SpecCard>
      ))}
    </SpecGrid>
  </StoryContainer>
);
