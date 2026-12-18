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
import * as React from 'react';
import styled, { css, keyframes } from 'styled-components';
import type { DefaultTheme } from 'styled-components';
import chroma from 'chroma-js';

import type { ColorVariant } from 'theme/sawmill';

type StyledBarProps = {
  $animated?: boolean;
  $striped?: boolean;
  $bsStyle?: ColorVariant;
  value: number;
  label?: string;
};

type ProgressBarProps = {
  bars?: Array<{
    animated?: boolean;
    striped?: boolean;
    bsStyle?: ColorVariant;
    value: number;
    label?: string;
  }>;
  className?: string;
};

const DEFAULT_BAR = {
  animated: false,
  bsStyle: 'info',
  label: undefined,
  striped: false,
  value: 0,
} as const;

const animatedStripes = keyframes`
  from {
    background-position: 40px 0;
  }

  to {
    background-position: 0 0;
  }
`;

// The bars use the filled component backgrounds of Luma buttons where there is one, so a blue, red or gray bar matches
// a button of that color. Info, success and warning have no filled token yet and use their variant color.
const FILLED_BACKGROUNDS = {
  primary: 'blue',
  danger: 'red',
  default: 'gray',
  gray: 'gray',
} as const;

// The label color with the higher contrast: the light or the dark text color of the theme. The theme's readableColor
// uses a fixed luminance threshold, which picks white text on the bright info and success colors.
const labelColor = (background: string, theme: DefaultTheme) => {
  const lightText = theme.utils.readableColor('#000000');
  const darkText = theme.utils.readableColor('#ffffff');

  return chroma.contrast(background, lightText) >= chroma.contrast(background, darkText) ? lightText : darkText;
};

const progressBarVariants = css<StyledBarProps>(({ $bsStyle, theme }) => {
  if (!$bsStyle) {
    return undefined;
  }

  const filled = FILLED_BACKGROUNDS[$bsStyle];

  if (filled) {
    return css`
      background-color: ${theme.colors.componentBackgrounds.filled[filled]};
      color: ${theme.colors.textAccents.default};
    `;
  }

  const background = theme.colors.variant[$bsStyle];

  return css`
    background-color: ${background};
    color: ${labelColor(background, theme)};
  `;
});

const ProgressWrap = styled.div(
  ({ theme }) => css`
    height: 20px;
    margin-bottom: 20px;
    overflow: hidden;
    background-color: ${theme.colors.componentBackgrounds.secondary.gray};
    border-radius: var(--mantine-radius-xxs);
    display: flex;
    align-items: center;
  `,
);

const Bar = styled.div<StyledBarProps>(({ $animated, $striped, theme, value }) => {
  const defaultStripColor = chroma(theme.colors.global.contentBackground).alpha(0.25).css();

  return css`
    height: 100%;
    font-size: ${theme.fonts.size.small};
    text-align: center;
    transition: width 500ms ease-in-out;
    width: ${value}%;
    max-width: 100%;
    ${
      ($animated || $striped) &&
      css`
        background-image: linear-gradient(
          45deg,
          ${defaultStripColor} 25%,
          transparent 25%,
          transparent 50%,
          ${defaultStripColor} 50%,
          ${defaultStripColor} 75%,
          transparent 75%,
          transparent
        );
        background-size: 40px 40px;
      `
    }
    ${
      $animated &&
      css`
        animation: ${animatedStripes} 2s linear infinite;
      `
    }
    ${progressBarVariants}
  `;
});

const ProgressBar = ({ bars = [DEFAULT_BAR], className = undefined }: ProgressBarProps) => (
  <ProgressWrap className={className}>
    {bars.map((bar, index) => {
      const { label, animated, bsStyle, striped, value } = { ...DEFAULT_BAR, ...bar };

      return (
        <Bar
          role="progressbar"
          aria-valuenow={value}
          aria-valuemin={0}
          aria-valuemax={100}
          aria-valuetext={label}
          key={`bar-${index}`} // eslint-disable-line react/no-array-index-key
          $animated={animated}
          $bsStyle={bsStyle}
          $striped={striped}
          value={value}>
          {label}
        </Bar>
      );
    })}
  </ProgressWrap>
);

export default ProgressBar;
export { Bar };
