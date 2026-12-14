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

import { BADGE_SIZES } from 'components/bootstrap/Badge';
import type { BadgeColor, BadgeSize } from 'components/bootstrap/Badge';

import { Chip, FilterChip, StreamStatusChip } from './ChipExamples';

import { Token } from '../../Foundation/shared';
import SpecGrid, { SpecCard, SpecPreview, SpecRow } from '../../Foundation/SpecGrid';

// Spec grids of the Chip page, see Foundation/SpecGrid.tsx.

const CIRCLE = 'radio_button_unchecked';
const noop = () => {};

export const ChipVariantsSpec = () => (
  <SpecGrid minColumnWidth={240}>
    <SpecCard
      preview={
        <SpecPreview $centered $height={72}>
          <FilterChip label="Source: nginx" onRemove={noop} />
        </SpecPreview>
      }
      title={<strong>Filter Chip</strong>}
      footer="Example: Source: nginx, Last 24 hours">
      Shows an applied filter and includes a remove button. Removing the chip removes the filter.
    </SpecCard>
    <SpecCard
      preview={
        <SpecPreview $centered $height={72}>
          <StreamStatusChip />
        </SpecPreview>
      }
      title={<strong>Status Chip</strong>}
      footer="Example: Running, Paused. Click it to try.">
      Shows the current status of an item. Clicking the chip changes the status. The icon on the right shows what a
      click will do, and the chip uses the color of the current status.
    </SpecCard>
  </SpecGrid>
);

const SIZE_SPECS: Record<BadgeSize, { height: string; text: string; icons: string }> = {
  sm: { height: '19px', text: 'tiny (~13px)', icons: '12px' },
  md: { height: '22px', text: 'tiny (~13px)', icons: '12px' },
  lg: { height: '28px', text: 'small (~14px)', icons: '16px' },
};

export const ChipSizesSpec = () => (
  <SpecGrid>
    {BADGE_SIZES.map((size) => (
      <SpecCard
        key={size}
        label={<Token>{`size="${size}"`}</Token>}
        preview={
          <SpecPreview $centered $height={72}>
            <Chip color="gray" size={size} leftIcon={CIRCLE} rightIcon={CIRCLE}>
              Chip
            </Chip>
          </SpecPreview>
        }
        title={`${SIZE_SPECS[size].height} high${size === 'md' ? ' (default)' : ''}`}
        meta={`Text ${SIZE_SPECS[size].text}, icons ${SIZE_SPECS[size].icons}`}
      />
    ))}
  </SpecGrid>
);

const PADDING_EXAMPLES: Array<{
  name: string;
  padding: string;
  leftIcon?: typeof CIRCLE;
  rightIcon?: typeof CIRCLE;
}> = [
  { name: 'No icon', padding: '8px / 8px' },
  { name: 'Left icon', padding: '4px / 8px', leftIcon: CIRCLE },
  { name: 'Right icon', padding: '8px / 4px', rightIcon: CIRCLE },
  { name: 'Both icons', padding: '4px / 4px', leftIcon: CIRCLE, rightIcon: CIRCLE },
];

export const ChipIconPaddingSpec = () => (
  <SpecGrid minColumnWidth={150}>
    {PADDING_EXAMPLES.map(({ name, padding, leftIcon, rightIcon }) => (
      <SpecCard
        key={name}
        preview={
          <SpecPreview $centered $height={72}>
            <Chip color="gray" leftIcon={leftIcon} rightIcon={rightIcon}>
              Chip
            </Chip>
          </SpecPreview>
        }
        title={padding}
        meta={`${name}, left / right`}
      />
    ))}
  </SpecGrid>
);

const CHIP_COLORS: Array<{ name: string; color: BadgeColor }> = [
  { name: 'Blue', color: 'primary' },
  { name: 'Red', color: 'danger' },
  { name: 'Green', color: 'success' },
  { name: 'Yellow', color: 'warning' },
  { name: 'Gray', color: 'gray' },
];

export const ChipColorsSpec = () => (
  <SpecGrid>
    {CHIP_COLORS.map(({ name, color }) => (
      <SpecCard
        key={color}
        label={<Token>{`color="${color}"`}</Token>}
        preview={
          <SpecPreview $centered $height={72}>
            <SpecRow>
              <Chip color={color} variant="light" leftIcon={CIRCLE}>
                Chip
              </Chip>
              <Chip color={color} variant="filled" leftIcon={CIRCLE}>
                Chip
              </Chip>
            </SpecRow>
          </SpecPreview>
        }
        title={name}
        meta="Light and filled"
      />
    ))}
  </SpecGrid>
);
