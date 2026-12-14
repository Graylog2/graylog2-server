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

import { Button } from 'components/bootstrap';
import { Icon } from 'components/common';

import { dividerBorder } from '../../Foundation/lumaTokens';
import SpecGrid, { SpecCard, SpecPreview } from '../../Foundation/SpecGrid';

// The Placement and Usage spec grid of the Button page, see Foundation/SpecGrid.tsx.
// The previews are small sketches of a modal, a form, a page header and a table, not the real components.

const Frame = styled.div<{ $elevated?: boolean }>(
  ({ theme, $elevated = false }) => css`
    width: 100%;
    display: flex;
    flex-direction: column;
    gap: ${theme.spacings.sm};
    padding: ${theme.spacings.md};
    border: ${dividerBorder(theme)};
    border-radius: var(--mantine-radius-md);
    background-color: ${theme.colors.surfaces[2]};
    ${$elevated && 'box-shadow: var(--mantine-shadow-md);'}
  `,
);

const Actions = styled.div<{ $align: 'start' | 'end' }>(
  ({ theme, $align }) => css`
    display: flex;
    justify-content: flex-${$align};
    gap: ${theme.spacings.sm};
  `,
);

const FrameTitle = styled.div<{ $large?: boolean }>(
  ({ theme, $large = false }) => css`
    font-size: ${$large ? theme.fonts.size.h3 : theme.fonts.size.large};
    color: ${theme.colors.text.primary};
  `,
);

const FrameText = styled.div(
  ({ theme }) => css`
    font-size: ${theme.fonts.size.small};
    color: ${theme.colors.text.secondary};
  `,
);

const FieldLabel = styled.div(
  ({ theme }) => css`
    font-weight: 600;
    font-size: ${theme.fonts.size.small};
  `,
);

const FakeInput = styled.div(
  ({ theme }) => css`
    padding: ${theme.spacings.xs} ${theme.spacings.sm};
    border: 1px solid ${theme.colors.input.border};
    border-radius: var(--mantine-radius-xxs);
    background-color: ${theme.colors.input.background};
    color: ${theme.colors.input.color};
    font-size: ${theme.fonts.size.small};
  `,
);

const HeaderRow = styled.div(
  ({ theme }) => css`
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: ${theme.spacings.sm};
    padding-bottom: ${theme.spacings.sm};
    border-bottom: ${dividerBorder(theme)};
  `,
);

const Placeholder = styled.div<{ $width: string }>(
  ({ theme, $width }) => css`
    width: ${$width};
    height: 8px;
    border-radius: var(--mantine-radius-xxs);
    background-color: ${theme.colors.surfaces[3]};
  `,
);

const TableRow = styled.div(
  ({ theme }) => css`
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: ${theme.spacings.sm};
    padding: ${theme.spacings.xs} 0;
    font-size: ${theme.fonts.size.small};

    & + & {
      border-top: ${dividerBorder(theme)};
    }
  `,
);

const TableHead = styled(TableRow)(
  ({ theme }) => css`
    color: ${theme.colors.text.secondary};
  `,
);

export const Verdict = styled.strong<{ $do: boolean }>(
  ({ theme, $do }) => css`
    display: inline-flex;
    align-items: center;
    gap: ${theme.spacings.xxs};
    color: ${$do ? theme.colors.textAccents.green : theme.colors.textAccents.red};
  `,
);

const PLACEMENTS = [
  {
    title: 'Modals and Dialogs',
    description:
      'Right-align actions in the footer. The primary or destructive action goes on the far right, with Cancel to its left as a gray outlined button.',
    preview: (
      <Frame $elevated>
        <FrameTitle>Delete Index Set?</FrameTitle>
        <FrameText>This permanently removes the index set and every message stored in it.</FrameText>
        <Actions $align="end">
          <Button variant="outlined">Cancel</Button>
          <Button bsStyle="danger">Delete index set</Button>
        </Actions>
      </Frame>
    ),
  },
  {
    title: 'Full-Page Forms',
    description:
      'Left-align actions under the fields so they sit on the user’s reading path, with Cancel first as a gray outlined button.',
    preview: (
      <Frame>
        <FieldLabel>Stream title</FieldLabel>
        <FakeInput>Firewall events</FakeInput>
        <Actions $align="start">
          <Button variant="outlined">Cancel</Button>
          <Button bsStyle="primary">Create stream</Button>
        </Actions>
      </Frame>
    ),
  },
  {
    title: 'Page Headers and Toolbars',
    description:
      'Right-align page-level actions in the header, with the primary on the far right. One primary per page.',
    preview: (
      <Frame>
        <HeaderRow>
          <FrameTitle $large>Streams</FrameTitle>
          <Actions $align="end">
            <Button variant="light">Export</Button>
            <Button bsStyle="primary">Create stream</Button>
          </Actions>
        </HeaderRow>
        <Placeholder $width="70%" />
        <Placeholder $width="40%" />
      </Frame>
    ),
  },
  {
    title: 'Table Rows',
    description:
      'Use xs tertiary buttons. Move destructive and rarely used actions into an overflow menu so they aren’t clicked by accident.',
    preview: (
      <Frame>
        <TableHead>
          <span>Stream</span>
          <span>Actions</span>
        </TableHead>
        {['Firewall events', 'Authentication logs'].map((stream) => (
          <TableRow key={stream}>
            <span>{stream}</span>
            <Actions $align="end">
              <Button bsSize="xs" variant="outlined">
                Edit
              </Button>
              <Button bsSize="xs" variant="outlined" leftIcon="more_horiz" aria-label={`More actions for ${stream}`} />
            </Actions>
          </TableRow>
        ))}
      </Frame>
    ),
  },
];

const PlacementCard = ({ title, description, preview }: (typeof PLACEMENTS)[number]) => (
  <SpecCard
    preview={
      <SpecPreview $centered $height={160}>
        {preview}
      </SpecPreview>
    }
    title={<strong>{title}</strong>}>
    {description}
  </SpecCard>
);

const DoDontCard = ({ isDo, children = undefined }: React.PropsWithChildren<{ isDo: boolean }>) => (
  <SpecCard
    preview={
      <SpecPreview $centered $height={72}>
        <Actions $align="end" style={{ width: '100%' }}>
          {isDo ? <Button variant="light">Save draft</Button> : <Button bsStyle="primary">Save draft</Button>}
          <Button bsStyle="primary">Publish</Button>
        </Actions>
      </SpecPreview>
    }
    title={
      <Verdict $do={isDo}>
        <Icon name={isDo ? 'check' : 'close'} /> {isDo ? 'Do' : 'Don’t'}
      </Verdict>
    }>
    {children}
  </SpecCard>
);

/** Where buttons go in modals, forms, page headers and tables, and how to combine them. */
const ButtonPlacement = () => (
  <SpecGrid minColumnWidth={380}>
    {PLACEMENTS.map((placement) => (
      <PlacementCard key={placement.title} {...placement} />
    ))}
    <DoDontCard isDo>
      Pair one primary with secondary or tertiary actions, so the most important choice is obvious.
    </DoDontCard>
    <DoDontCard isDo={false}>
      Don’t place two primary buttons side by side. When everything is emphasized, nothing is.
    </DoDontCard>
  </SpecGrid>
);

export default ButtonPlacement;
