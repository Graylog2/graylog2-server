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

import { Alert } from 'components/bootstrap';

import { AlertPartsSpec, AlertVariantsSpec } from './AlertSpecs';

const meta = {
  title: 'Components/Feedback/Alert',
  component: Alert,
  parameters: {
    layout: 'padded',
  },
  argTypes: {
    bsStyle: {
      control: { type: 'select' },
      options: ['info', 'success', 'warning', 'danger', 'default'],
      description: 'The status of the alert. Sets the colors and the icon.',
      table: {
        type: { summary: "'info' | 'success' | 'warning' | 'danger' | 'default'" },
        defaultValue: { summary: 'default' },
      },
    },
    title: {
      control: 'text',
      description: 'A short summary in bold above the message.',
      table: { type: { summary: 'ReactNode' } },
    },
    children: {
      control: 'text',
      description: 'The message.',
      table: { type: { summary: 'ReactNode' } },
    },
    noIcon: { control: 'boolean', description: 'Hides the status icon.' },
    compact: { control: 'boolean', description: 'Less padding, for alerts inside forms, cards or tables.' },
    onDismiss: {
      control: false,
      description: 'Shows a close button, labeled "Close alert", which calls this function.',
      table: { type: { summary: '() => void' } },
    },
    className: { table: { disable: true } },
    style: { table: { disable: true } },
  },
  args: {
    bsStyle: 'warning',
    title: 'Index set almost full',
    children: 'Rotate or delete indices to free up space.',
    noIcon: false,
    compact: false,
  },
} satisfies Meta<typeof Alert>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};

// ─── Specs ─────────────────────────────────────────────────────────────────

const SPEC_PARAMETERS = { controls: { disable: true }, layout: 'padded' };

export const Variants: Story = { parameters: SPEC_PARAMETERS, render: () => <AlertVariantsSpec /> };

export const Parts: Story = { parameters: SPEC_PARAMETERS, render: () => <AlertPartsSpec /> };
