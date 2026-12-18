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

import { Button } from 'components/bootstrap';
import PageHeader from 'components/common/PageHeader';

const meta = {
  title: 'Page Components/PageHeader',
  component: PageHeader,
  parameters: {
    layout: 'padded',
  },
  argTypes: {
    title: { control: 'text', description: 'The page title', table: { type: { summary: 'React.ReactNode' } } },
    actions: {
      control: false,
      description:
        'The page actions, shown on the right in line with the title: a tertiary and a secondary button, then the primary button',
      table: { type: { summary: 'React.ReactElement' } },
    },
    // Not part of the Luma page header. Existing pages still pass them, so the component keeps supporting them for now.
    children: { table: { disable: true } },
    subpage: { table: { disable: true } },
    documentationLink: { table: { disable: true } },
    topActions: { table: { disable: true } },
    lifecycle: {
      control: { type: 'select' },
      options: [undefined, 'experimental', 'legacy'],
      description: 'Marks the feature as experimental or legacy with a badge next to the title',
      table: { type: { summary: "'experimental' | 'legacy'" } },
    },
    lifecycleMessage: {
      control: 'text',
      description: 'Tooltip of the lifecycle badge. Defaults to a standard message.',
      table: { type: { summary: 'React.ReactNode' } },
    },
    onBack: {
      control: false,
      description: 'Shows a back button to the left of the title, which calls this function',
      table: { type: { summary: '() => void' } },
    },
    className: { table: { disable: true } },
  },
  args: {
    title: 'Page Title',
    onBack: () => {},
    actions: (
      <>
        <Button variant="outlined">Tertiary button</Button>
        <Button variant="light">Secondary button</Button>
        <Button bsStyle="primary">Primary button</Button>
      </>
    ),
  },
} satisfies Meta<typeof PageHeader>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};
