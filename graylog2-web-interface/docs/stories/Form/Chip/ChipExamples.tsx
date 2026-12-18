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
import { useState } from 'react';
import styled from 'styled-components';

import { Badge } from 'components/bootstrap';
import type { BadgeColor, BadgeProps, BadgeSize } from 'components/bootstrap/Badge';
import { IconButton } from 'components/common';

// There is no Chip component yet. These examples build the chip from existing components: the Chip style below
// is a Badge, a filter chip adds a remove IconButton, and a status chip is the Chip as a button that switches status.

// ─── Chip style ────────────────────────────────────────────────────────────
// Luma chip spec on top of the Badge: radius lg, fixed heights of 19 / 22 / 28px,
// padding 0 top and bottom, content centered vertically, icons 12px for sm and md, 16px for lg.
// The font weight (600) and text sizes come from the Badge: fonts.size.tiny for sm and md, fonts.size.small for lg.
// Left and right padding: 4px on a side with an icon (or the dot, or a remove button), 8px on a side without.

const ICON_SIZES: Record<BadgeSize, string> = { sm: '0.75rem', md: '0.75rem', lg: '1rem' };
const HEIGHTS: Record<BadgeSize, string> = { sm: '19px', md: '22px', lg: '28px' };
const PADDING_WITH_ICON = '4px';
const PADDING_WITHOUT_ICON = '8px';

// The remove icon of a filter chip fills the chip's height with 4px above, below and on both sides: its visible
// circle is the inside of the chip (height minus the 2px border) minus 2 × 4px. At weight 500 the circle of Material's
// cancel glyph covers 20.3 of its 24 units, so the font size is 24 / 20.3 of the circle. The rest of the glyph box
// (the inset) is empty, so the space before and after the glyph box is 4px minus the inset.
const REMOVE_ICON_SPACING = '4px';
const REMOVE_TARGET_WIDTH = '24px';
const removeIconSize = (size: BadgeSize) => `(${HEIGHTS[size]} - 2px - 2 * ${REMOVE_ICON_SPACING})`;
const removeIconFontSize = (size: BadgeSize) => `calc(${removeIconSize(size)} * 24 / 20.3)`;
const removeIconSpacing = (size: BadgeSize) =>
  `calc(${REMOVE_ICON_SPACING} - (${removeIconSize(size)} * 24 / 20.3 - ${removeIconSize(size)}) / 2)`;

const StyledChip = styled(Badge)<{ $paddingLeft: string; $paddingRight: string; $endsWithButton: boolean }>`
  && {
    display: inline-flex;
    align-items: center;
    height: ${({ size = 'md' }) => HEIGHTS[size]};
    padding: 0 ${({ $paddingRight }) => $paddingRight} 0 ${({ $paddingLeft }) => $paddingLeft};
    border-radius: var(--mantine-radius-lg);
  }

  &&:focus-visible {
    outline: 2px solid ${({ theme }) => theme.colors.input.borderFocus};
    outline-offset: 2px;
  }

  && .material-symbols-rounded {
    font-size: ${({ size = 'md' }) => ICON_SIZES[size]};
  }

  /* Centers a button inside the label, e.g. the remove button of a filter chip, instead of placing it on the text baseline. */
  && .mantine-Badge-label > * {
    display: inline-flex;
    align-items: center;
    /* Lets the click target of the end button reach into the chip's padding. */
    ${({ $endsWithButton }) => $endsWithButton && 'overflow: visible;'}
  }
`;

export type ChipProps = BadgeProps & {
  /** The chip ends with a button, e.g. the remove button of a filter chip. Counts as an icon on the right. */
  endsWithButton?: boolean;
};

export const Chip = ({
  endsWithButton = false,
  leftIcon = undefined,
  rightIcon = undefined,
  dot = false,
  ...badgeProps
}: ChipProps) => {
  const hasLeftIcon = Boolean(leftIcon) || dot;
  const hasRightIcon = Boolean(rightIcon) || endsWithButton;
  const paddingRight = hasRightIcon ? PADDING_WITH_ICON : PADDING_WITHOUT_ICON;

  return (
    <StyledChip
      {...badgeProps}
      leftIcon={leftIcon}
      rightIcon={rightIcon}
      dot={dot}
      $paddingLeft={hasLeftIcon ? PADDING_WITH_ICON : PADDING_WITHOUT_ICON}
      $paddingRight={endsWithButton ? removeIconSpacing(badgeProps.size ?? 'md') : paddingRight}
      $endsWithButton={endsWithButton}
    />
  );
};

// ─── Filter chip ───────────────────────────────────────────────────────────

type FilterChipProps = {
  label: string;
  onRemove: () => void;
  size?: BadgeSize;
};

// The button is as wide as the glyph box and as tall as the inside of the chip. A transparent ::before, from the
// chip's right edge, keeps the click target 24px wide.
const RemoveButton = styled(IconButton)<{ $size: BadgeSize }>`
  && {
    position: relative;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: ${({ $size }) => removeIconFontSize($size)};
    min-width: 0;
    height: calc(${({ $size }) => HEIGHTS[$size]} - 2px);
    margin: 0 0 0 ${({ $size }) => removeIconSpacing($size)};
    padding: 0;
    overflow: visible;
    /* The icon uses the text color of the chip. */
    color: inherit;
    line-height: 1;
    vertical-align: middle;
  }

  &&& .material-symbols-rounded {
    font-size: ${({ $size }) => removeIconFontSize($size)};
  }

  && .mantine-Button-label {
    overflow: visible;
  }

  /* Overrides Mantine's loading overlay, which also uses ::before (moved up, tinted, without pointer events). */
  &&&::before {
    content: '';
    position: absolute;
    top: 0;
    right: calc(-1 * ${({ $size }) => removeIconSpacing($size)});
    bottom: 0;
    left: auto;
    width: ${REMOVE_TARGET_WIDTH};
    height: auto;
    transform: none;
    background: transparent;
    pointer-events: auto;
  }
`;

export const FilterChip = ({ label, onRemove, size = 'md' }: FilterChipProps) => (
  <Chip color="gray" variant="light" size={size} endsWithButton>
    {label}
    <RemoveButton name="cancel" size="xs" $size={size} title={`Remove filter ${label}`} onClick={onRemove} />
  </Chip>
);

// ─── Status chip ───────────────────────────────────────────────────────────

// Clicking the chip switches to the next status. The right icon shows what a click does.
type Status = { label: string; color: BadgeColor; action: string; actionIcon: BadgeProps['rightIcon'] };

const STREAM_STATUSES: Array<Status> = [
  { label: 'Running', color: 'success', action: 'Pause stream', actionIcon: 'pause' },
  { label: 'Paused', color: 'warning', action: 'Start stream', actionIcon: 'play_arrow' },
];

type StatusChipProps = {
  status: Status;
  onClick: () => void;
};

const StatusChip = ({ status, onClick }: StatusChipProps) => (
  <Chip
    color={status.color}
    variant="light"
    dot
    rightIcon={status.actionIcon}
    onClick={onClick}
    title={status.action}
    aria-label={`Status: ${status.label}, ${status.action.toLowerCase()}`}>
    {status.label}
  </Chip>
);

export const StreamStatusChip = () => {
  const [statusIndex, setStatusIndex] = useState(0);

  return (
    <StatusChip
      status={STREAM_STATUSES[statusIndex]}
      onClick={() => setStatusIndex((current) => (current + 1) % STREAM_STATUSES.length)}
    />
  );
};
