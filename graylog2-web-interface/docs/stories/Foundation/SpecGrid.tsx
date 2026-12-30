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
import styled, { css } from 'styled-components';

import { dividerBorder } from './lumaTokens';

/*
 * The card grid of the graylog-luma docs. Use it on every page that describes the tokens, variants or options
 * of a component, e.g. the Spacing & Radius page or the hierarchy of the Button page.
 *
 * <SpecGrid>
 *   <SpecCard label={<Token>theme.spacings.md</Token>} preview={...} title="17 px" meta="1.04 rem">
 *     Default gap in flex and grid layouts.
 *   </SpecCard>
 * </SpecGrid>
 */

const Grid = styled.div<{ $minColumnWidth: number; $maxColumns: number }>(
  ({ theme, $minColumnWidth, $maxColumns }) => css`
    display: grid;

    /* At most $maxColumns cards per row. Fewer cards than fit in a row stretch to fill the width. */
    grid-template-columns: repeat(auto-fit, minmax(max(${$minColumnWidth}px, ${100 / $maxColumns}%), 1fr));
    margin: ${theme.spacings.md} 0 ${theme.spacings.xl};
    border: ${dividerBorder(theme)};
    border-radius: var(--mantine-radius-md);
    overflow: hidden;
    background-color: ${theme.colors.surfaces[2]};
  `,
);

// Each cell draws its right and bottom border. The grid's own border and overflow hide the outer ones.
const Cell = styled.div(
  ({ theme }) => css`
    display: flex;
    flex-direction: column;
    gap: ${theme.spacings.sm};
    padding: ${theme.spacings.md};
    margin: 0 -1px -1px 0;
    border-right: ${dividerBorder(theme)};
    border-bottom: ${dividerBorder(theme)};
  `,
);

/** The visual of a card. Content sits at the bottom left, so visuals of different sizes line up, or centered with `$centered`. */
export const SpecPreview = styled.div<{ $height?: number; $centered?: boolean }>(
  ({ $height, $centered = false }) => css`
    display: flex;
    align-items: ${$centered ? 'center' : 'flex-end'};
    ${$height !== undefined && `min-height: ${$height}px;`}
  `,
);

/** Lays out several examples in a preview side by side, wrapping when needed. */
export const SpecRow = styled.div(
  ({ theme }) => css`
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: ${theme.spacings.xs};
  `,
);

/** Stacks several examples in a preview. */
export const SpecStack = styled.div(
  ({ theme }) => css`
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: ${theme.spacings.xs};
  `,
);

const Title = styled.div(
  ({ theme }) => css`
    font-size: ${theme.fonts.size.body};
  `,
);

const Meta = styled.div(
  ({ theme }) => css`
    font-size: ${theme.fonts.size.small};
    color: ${theme.colors.text.secondary};
  `,
);

const Description = styled.div(
  ({ theme }) => css`
    flex: 1;
    font-size: ${theme.fonts.size.small};
    color: ${theme.colors.text.secondary};
  `,
);

const Footer = styled.div(
  ({ theme }) => css`
    font-size: ${theme.fonts.size.small};
    color: ${theme.colors.text.secondary};
  `,
);

type SpecCardProps = React.PropsWithChildren<{
  /** Shown at the top, usually a copyable Token. */
  label?: React.ReactNode;
  /** The visual, usually wrapped in SpecPreview. */
  preview?: React.ReactNode;
  title?: React.ReactNode;
  /** Shown below the title, e.g. the rem value. */
  meta?: React.ReactNode;
  /** Shown at the bottom, e.g. examples. */
  footer?: React.ReactNode;
}>;

export const SpecCard = ({
  label = undefined,
  preview = undefined,
  title = undefined,
  meta = undefined,
  footer = undefined,
  children = undefined,
}: SpecCardProps) => (
  <Cell>
    {label && <div>{label}</div>}
    {preview}
    {(title || meta) && (
      <div>
        {title && <Title>{title}</Title>}
        {meta && <Meta>{meta}</Meta>}
      </div>
    )}
    {children && <Description>{children}</Description>}
    {footer && <Footer>{footer}</Footer>}
  </Cell>
);

type Props = React.PropsWithChildren<{
  /** The narrowest a card gets before the grid wraps to fewer columns. */
  minColumnWidth?: number;
  /** The most cards in a row. */
  maxColumns?: number;
}>;

const SpecGrid = ({ children = undefined, minColumnWidth = 180, maxColumns = 5 }: Props) => (
  <Grid $minColumnWidth={minColumnWidth} $maxColumns={maxColumns}>
    {children}
  </Grid>
);

export default SpecGrid;
