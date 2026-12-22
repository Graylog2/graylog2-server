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
import styled, { css, useTheme } from 'styled-components';
import { useMantineTheme } from '@mantine/core';

import { StoryContainer, Token } from './shared';
import SpecGrid, { SpecCard, SpecPreview } from './SpecGrid';
import { dividerBorder } from './lumaTokens';

const ROOT_FONT_SIZE_PX = 16;

const remToPx = (rem: number) => Math.round(rem * ROOT_FONT_SIZE_PX * 100) / 100;

// Mantine radius values look like "calc(0.25rem * var(--mantine-scale))".
const parseRem = (value: string | number) =>
  typeof value === 'number' ? value / ROOT_FONT_SIZE_PX : parseFloat(String(value).replace(/^calc\(/, ''));

// ─── Spacing ───────────────────────────────────────────────────────────────

const SpacingSquare = styled.div<{ $size: number }>(
  ({ theme, $size }) => css`
    width: ${$size}px;
    height: ${$size}px;
    background-color: ${theme.colors.componentBackgrounds.filled.blue};
  `,
);

type SpacingKey = 'xxs' | 'xs' | 'sm' | 'md' | 'lg' | 'xl' | 'xxl';

const SPACINGS: Array<{ key: SpacingKey; usage: string }> = [
  { key: 'xxs', usage: 'Border widths and the smallest gaps. Not for padding or layout gaps.' },
  { key: 'xs', usage: 'Padding in compact elements like chips and badges. Gap between an icon and its label.' },
  {
    key: 'sm',
    usage: 'Padding inside components like inputs, list items and table cells. Gap between a label and its control.',
  },
  { key: 'md', usage: 'Default gap in flex and grid layouts. Padding inside medium containers.' },
  { key: 'lg', usage: 'Margin between distinct groups in a panel. Padding of empty states and dialog content.' },
  { key: 'xl', usage: 'Separation between major sections of a page. Use sparingly.' },
  { key: 'xxl', usage: 'Page-level whitespace only. Rarely needed in components.' },
];

export const SpacingsDoc = () => {
  const theme = useTheme();
  const largest = theme.spacings.px.xxl;

  return (
    <StoryContainer>
      <SpecGrid>
        {SPACINGS.map(({ key, usage }) => (
          <SpecCard
            key={key}
            label={<Token>{`theme.spacings.${key}`}</Token>}
            preview={
              <SpecPreview $height={largest}>
                <SpacingSquare $size={theme.spacings.px[key]} />
              </SpecPreview>
            }
            title={`${theme.spacings.px[key]} px`}
            meta={`${parseRem(theme.spacings[key])} rem`}>
            {usage}
          </SpecCard>
        ))}
      </SpecGrid>
    </StoryContainer>
  );
};

// ─── Corner radius ─────────────────────────────────────────────────────────

const RADIUS_BOX_SIZE = 112;
const CORNER_SIZE = 36;

// A container with the radius applied. The accent square in its top right corner is clipped by the radius,
// so the curve of the corner is easy to see.
const RadiusBox = styled.div<{ $radius: string }>(
  ({ theme, $radius }) => css`
    position: relative;
    width: ${RADIUS_BOX_SIZE}px;
    height: ${RADIUS_BOX_SIZE}px;
    border: ${dividerBorder(theme)};
    border-radius: ${$radius};
    background-color: ${theme.colors.surfaces[3]};
    overflow: hidden;
  `,
);

const Corner = styled.div(
  ({ theme }) => css`
    position: absolute;
    top: 0;
    right: 0;
    width: ${CORNER_SIZE}px;
    height: ${CORNER_SIZE}px;
    background-color: ${theme.colors.componentBackgrounds.filled.blue};
  `,
);

type RadiusKey = 'xxs' | 'sm' | 'md' | 'lg';

// The Luma radius tokens, set in src/theme/sawmill/mantine/Sawmill.ts.
const RADII: Array<{ key: RadiusKey; usage: string }> = [
  { key: 'xxs', usage: 'Small elements, e.g. the SegmentedControl.' },
  { key: 'sm', usage: 'Small containers.' },
  { key: 'md', usage: 'Medium containers.' },
  { key: 'lg', usage: 'Large containers.' },
];

export const RadiusDoc = () => {
  const mantineTheme = useMantineTheme();

  return (
    <StoryContainer>
      <SpecGrid>
        <SpecCard
          label={<Token>radius=&#123;0&#125;</Token>}
          preview={
            <RadiusBox $radius="0">
              <Corner />
            </RadiusBox>
          }
          title="0 px"
          meta="0 rem">
          The default. Mantine components without a radius prop have square corners.
        </SpecCard>
        {RADII.map(({ key, usage }) => {
          const rem = parseRem(mantineTheme.radius[key]);

          return (
            <SpecCard
              key={key}
              label={<Token>{`radius="${key}"`}</Token>}
              preview={
                <RadiusBox $radius={`${rem}rem`}>
                  <Corner />
                </RadiusBox>
              }
              title={`${remToPx(rem)} px`}
              meta={`${rem} rem`}>
              {usage}
            </SpecCard>
          );
        })}
      </SpecGrid>
    </StoryContainer>
  );
};
