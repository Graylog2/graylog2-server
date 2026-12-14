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

import { TRANSITION_NAMES, TransitionPlayground, TransitionsSpec } from './AnimationsExamples';

const meta = {
  title: 'Foundation/Animations',
  component: TransitionPlayground,
  parameters: { layout: 'padded' },
  argTypes: {
    transition: {
      control: { type: 'select' },
      options: TRANSITION_NAMES,
      description: 'The name of a premade transition, or a custom transition object.',
      table: { type: { summary: 'MantineTransition' }, defaultValue: { summary: 'fade' } },
    },
    duration: {
      control: { type: 'number', min: 0, step: 50 },
      description: 'Duration of the enter transition in ms.',
      table: { defaultValue: { summary: '250' } },
    },
    exitDuration: {
      control: { type: 'number', min: 0, step: 50 },
      description: 'Duration of the exit transition in ms.',
      table: { defaultValue: { summary: 'duration' } },
    },
    timingFunction: {
      control: { type: 'select' },
      options: ['ease', 'ease-in', 'ease-out', 'ease-in-out', 'linear'],
      description: 'CSS timing function of the transition.',
      table: { defaultValue: { summary: 'ease' } },
    },
    enterDelay: {
      control: { type: 'number', min: 0, step: 50 },
      description: 'Delay in ms before the enter transition starts.',
    },
    exitDelay: {
      control: { type: 'number', min: 0, step: 50 },
      description: 'Delay in ms before the exit transition starts.',
    },
    keepMounted: {
      control: 'boolean',
      description: 'Keeps the hidden element in the DOM with display: none, instead of unmounting it.',
      table: { defaultValue: { summary: 'false' } },
    },
  },
  args: {
    transition: 'fade',
    duration: 250,
    timingFunction: 'ease',
    keepMounted: false,
  },
} satisfies Meta<typeof TransitionPlayground>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};

export const Transitions: Story = {
  parameters: { controls: { disable: true } },
  render: () => <TransitionsSpec />,
};
