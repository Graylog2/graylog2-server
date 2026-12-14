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
import type { Meta, StoryObj } from '@storybook/react-webpack5';
import { fn } from 'storybook/test';

import { BADGE_SIZES } from 'components/bootstrap/Badge';

import { FilterChip, StreamStatusChip } from './ChipExamples';
import { ChipColorsSpec, ChipIconPaddingSpec, ChipSizesSpec, ChipVariantsSpec } from './ChipSpecs';

// ─── Stories ───────────────────────────────────────────────────────────────

const meta = {
  title: 'Components/Inputs/Chip',
  component: FilterChip,
  parameters: {
    layout: 'centered',
  },
  argTypes: {
    label: {
      control: 'text',
      description: 'The applied filter, with field and value where helpful',
      table: { type: { summary: 'string' } },
    },
    onRemove: {
      control: false,
      description: 'Called when the remove button is clicked. Removes the filter.',
      table: { type: { summary: '() => void' } },
    },
    size: {
      control: { type: 'select' },
      options: BADGE_SIZES,
      description: 'Chip size. Icons are 12px for sm and md, 16px for lg.',
      table: {
        type: { summary: BADGE_SIZES.map((value) => `'${value}'`).join(' | ') },
        defaultValue: { summary: "'md'" },
      },
    },
  },
  args: { label: 'Source: nginx', onRemove: fn() },
} satisfies Meta<typeof FilterChip>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};

const APPLIED_FILTERS = ['Source: nginx', 'Level: Error', 'Last 24 hours'];

const AppliedFilters = () => {
  const [filters, setFilters] = useState(APPLIED_FILTERS);

  return (
    <div style={{ display: 'flex', gap: '8px', alignItems: 'center', flexWrap: 'wrap' }}>
      {filters.map((filter) => (
        <FilterChip
          key={filter}
          label={filter}
          onRemove={() => setFilters((current) => current.filter((value) => value !== filter))}
        />
      ))}
      {filters.length === 0 && <span>No filters applied.</span>}
    </div>
  );
};

export const FilterChips: Story = {
  parameters: { controls: { disable: true } },
  render: () => <AppliedFilters />,
};

export const StatusChips: Story = {
  parameters: { controls: { disable: true } },
  render: () => <StreamStatusChip />,
};

// ─── Specs ─────────────────────────────────────────────────────────────────

const SPEC_PARAMETERS = { controls: { disable: true }, layout: 'padded' };

export const Variants: Story = { parameters: SPEC_PARAMETERS, render: () => <ChipVariantsSpec /> };

export const Sizes: Story = { parameters: SPEC_PARAMETERS, render: () => <ChipSizesSpec /> };

export const IconPadding: Story = { parameters: SPEC_PARAMETERS, render: () => <ChipIconPaddingSpec /> };

export const Colors: Story = { parameters: SPEC_PARAMETERS, render: () => <ChipColorsSpec /> };
