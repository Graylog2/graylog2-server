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
import styled from 'styled-components';
import type { Meta, StoryObj } from '@storybook/react-webpack5';

import StatCard from 'components/common/StatCard/StatCard';

import { StatCardPartsSpec, StatCardRow, StatCardVariantsSpec } from './StatCardSpecs';

// The playground card has the width it gets in a row of cards.
const Column = styled.div`
  max-width: 220px;
`;

const meta = {
  title: 'Page Components/StatCard',
  component: StatCard,
  parameters: {
    layout: 'padded',
  },
  decorators: [
    (Story) => (
      <Column>
        <Story />
      </Column>
    ),
  ],
  argTypes: {
    label: {
      control: 'text',
      description: 'What is counted, e.g. "Offline". Sentence case.',
      table: { type: { summary: 'string | ReactNode' } },
    },
    value: {
      control: 'text',
      description: 'The number, formatted, e.g. "1.2M".',
      table: { type: { summary: 'number | ReactNode' } },
    },
    subValue: {
      control: 'text',
      description: 'Context below the value, e.g. "of 2M this month".',
      table: { type: { summary: 'string | ReactNode' } },
    },
    helpText: {
      control: 'text',
      description: 'Explains what is counted, behind the help icon in the top-right corner.',
      table: { type: { summary: 'ReactNode' } },
    },
    variant: {
      control: { type: 'select' },
      options: ['default', 'success', 'warning', 'danger', 'primary'],
      description: 'Adds a 3px left border in the status color. `default` has none.',
      table: { type: { summary: "'default' | 'success' | 'warning' | 'danger' | 'primary'" } },
    },
    onClick: {
      control: false,
      description: 'Makes the card clickable, e.g. to open the list behind the count.',
      table: { type: { summary: '() => void' } },
    },
    className: { table: { disable: true } },
  },
  args: {
    label: 'Offline',
    value: 8,
    subValue: '',
    helpText: 'Instances that missed their heartbeat.',
    variant: 'warning',
    onClick: () => {},
  },
} satisfies Meta<typeof StatCard>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};

// ─── Specs ─────────────────────────────────────────────────────────────────

const SPEC_PARAMETERS = { controls: { disable: true }, layout: 'padded' };
const NO_COLUMN = [(Story: React.ComponentType) => <Story />];

export const Variants: Story = {
  parameters: SPEC_PARAMETERS,
  decorators: NO_COLUMN,
  render: () => <StatCardVariantsSpec />,
};

export const Parts: Story = { parameters: SPEC_PARAMETERS, decorators: NO_COLUMN, render: () => <StatCardPartsSpec /> };

export const InARow: Story = { parameters: SPEC_PARAMETERS, decorators: NO_COLUMN, render: () => <StatCardRow /> };
