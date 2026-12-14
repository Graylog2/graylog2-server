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

import { Well } from 'components/bootstrap';

const meta = {
  title: 'Page Components/Well',
  component: Well,
  parameters: { layout: 'padded' },
  argTypes: {
    bsSize: {
      control: { type: 'select' },
      options: [undefined, 'small'],
      description: '"small" uses `spacings.sm` padding instead of `spacings.md`.',
    },
    children: { control: 'text', description: 'The content of the well.' },
    className: { table: { disable: true } },
    style: { table: { disable: true } },
  },
  args: {
    children: 'Collects firewall logs from all edge routers and splits them into streams by zone.',
  },
} satisfies Meta<typeof Well>;

export default meta;
type Story = StoryObj<typeof meta>;

/** Content shown as it is, e.g. the description of a content pack. */
export const Default: Story = {};

/** `bsSize="small"`, e.g. the body template of a notification. */
export const Small: Story = {
  parameters: { controls: { disable: true } },
  render: () => (
    <Well bsSize="small">
      <pre style={{ margin: 0, whiteSpace: 'pre-wrap' }}>
        {/* Notification templates use ${…} placeholders, these are not JavaScript templates. */}
        {/* eslint-disable-next-line no-template-curly-in-string */}
        {'--- [Event Definition] ---\nTitle: ${event_definition_title}\nPriority: ${event.priority}'}
      </pre>
    </Well>
  ),
};
