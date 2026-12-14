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
import type { Meta, StoryObj } from '@storybook/react-webpack5';
import { fn } from 'storybook/test';

import { SegmentedControl } from 'components/bootstrap';
import { SEGMENTED_CONTROL_SIZES } from 'components/bootstrap/SegmentedControl';

import { SegmentedControlSizesSpec } from './SegmentedControlSpecs';

const meta = {
  title: 'Components/Navigation/SegmentedControl',
  component: SegmentedControl,
  parameters: {
    layout: 'centered',
  },
  argTypes: {
    size: {
      control: { type: 'select' },
      options: SEGMENTED_CONTROL_SIZES,
      description: 'Matches the button sizes: the track has the height and font size of a button of the same size.',
      table: {
        type: { summary: SEGMENTED_CONTROL_SIZES.map((value) => `'${value}'`).join(' | ') },
        defaultValue: { summary: "'md'" },
      },
    },
    disabled: { control: 'boolean' },
    className: { table: { disable: true } },
    radius: { table: { disable: true } },
    value: { table: { disable: true } },
  },
  args: { onChange: fn() },
} satisfies Meta<typeof SegmentedControl>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {
  args: {
    data: [
      { label: 'Day', value: 'day' },
      { label: 'Week', value: 'week' },
      { label: 'Month', value: 'month' },
    ],
    defaultValue: 'week',
  },
};

export const Disabled: Story = {
  args: {
    ...Default.args,
    disabled: true,
  },
};

export const Sizes: Story = {
  args: Default.args,
  parameters: { controls: { disable: true }, layout: 'padded' },
  render: () => <SegmentedControlSizesSpec />,
};
