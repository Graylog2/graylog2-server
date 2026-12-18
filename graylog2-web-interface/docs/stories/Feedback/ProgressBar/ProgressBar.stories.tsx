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

import ProgressBar from 'components/common/ProgressBar';
import type { ColorVariant } from 'theme/sawmill';

const COLOR_VARIANTS: Array<ColorVariant> = ['info', 'primary', 'success', 'warning', 'danger', 'default', 'gray'];

type StoryArgs = {
  value: number;
  label?: string;
  bsStyle?: ColorVariant;
  striped?: boolean;
  animated?: boolean;
};

const meta = {
  title: 'Components/Feedback/ProgressBar',
  parameters: { layout: 'padded' },
  argTypes: {
    value: {
      control: { type: 'range', min: 0, max: 100, step: 1 },
      description: 'Progress in percent, from 0 to 100.',
    },
    label: { control: 'text', description: 'Text inside the bar, e.g. the percentage.' },
    bsStyle: {
      control: { type: 'select' },
      options: COLOR_VARIANTS,
      description: 'Color of the bar.',
      table: { type: { summary: COLOR_VARIANTS.map((variant) => `'${variant}'`).join(' | ') } },
    },
    striped: { control: 'boolean', description: 'Shows diagonal stripes on the bar.' },
    animated: { control: 'boolean', description: 'Moves the stripes, while the progress is still running.' },
  },
  args: { value: 60, label: '60%', bsStyle: 'info', striped: false, animated: false },
} satisfies Meta<StoryArgs>;

export default meta;
type Story = StoryObj<typeof meta>;

/** One bar, with the percentage as its label. */
export const Default: Story = {
  render: ({ value, label, bsStyle, striped, animated }) => (
    <ProgressBar bars={[{ value, label, bsStyle, striped, animated }]} />
  ),
};

const VariantRow = styled.div`
  display: grid;
  grid-template-columns: 80px 1fr;
  align-items: center;
  gap: ${({ theme }) => theme.spacings.sm};
`;

/** The colors of `bsStyle`. `info` is the default. */
export const Variants: Story = {
  parameters: { controls: { disable: true } },
  render: () => (
    <>
      {COLOR_VARIANTS.map((variant) => (
        <VariantRow key={variant}>
          <code>{variant}</code>
          <ProgressBar bars={[{ value: 60, label: '60%', bsStyle: variant }]} />
        </VariantRow>
      ))}
    </>
  ),
};

/** Moving stripes show that a task is still running, e.g. a system job or an upload. */
export const Animated: Story = {
  parameters: { controls: { disable: true } },
  render: () => <ProgressBar bars={[{ value: 45, label: '45%', bsStyle: 'info', striped: true, animated: true }]} />,
};

/** Several bars next to each other show the parts of a total, e.g. the used and the committed heap of a node. */
export const Stacked: Story = {
  parameters: { controls: { disable: true } },
  render: () => (
    <ProgressBar
      bars={[
        { value: 35, bsStyle: 'primary' },
        { value: 25, bsStyle: 'warning' },
      ]}
    />
  ),
};
