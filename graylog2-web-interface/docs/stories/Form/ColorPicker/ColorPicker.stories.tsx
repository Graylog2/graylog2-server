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

import ColorPicker from 'components/common/ColorPicker';
import HexColorPicker from 'components/common/color-picker/HexColorPicker';

const meta = {
  title: 'Components/Color Picker/ColorPicker',
  component: ColorPicker,
  parameters: {
    layout: 'centered',
    docs: {
      description: {
        component: [
          'Lets the user pick a color from a fixed set of swatches, grouped by hue.',
          'Pass `colors` to replace the default palette. Use `ColorPickerPopover` to show it behind a trigger.',
          'Use `HexColorPicker` instead when the user needs to pick any color, e.g. for theme colors.',
        ].join('\n'),
      },
    },
  },
  tags: ['autodocs'],
  args: {
    onChange: fn(),
  },
} satisfies Meta<typeof ColorPicker>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {
  args: {
    color: '#f06292',
  },
};

export const CustomColors: Story = {
  args: {
    colors: [
      ['#b71c1c', '#ce5246', '#e27c72'],
      ['#0d47a1', '#4b6ab7', '#738fce'],
    ],
  },
};

export const AnyColor: StoryObj<typeof HexColorPicker> = {
  render: () => <HexColorPicker color="#702785" onChange={fn()} />,
};
