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

import { Button } from 'components/bootstrap';
import { Icon, IconButton, Tooltip } from 'components/common';

// Leaves room around the target, so the open tooltip fits into the story canvas.
const Stage = styled.div`
  display: flex;
  align-items: center;
  gap: 24px;
  min-height: 120px;
  padding: 48px 24px;
`;

const meta = {
  title: 'Components/Overlays/Tooltip',
  component: Tooltip,
  parameters: {
    layout: 'padded',
  },
  decorators: [
    (Story) => (
      <Stage>
        <Story />
      </Stage>
    ),
  ],
  argTypes: {
    label: { control: { type: 'text' }, description: 'Content of the tooltip.' },
    position: {
      control: { type: 'select' },
      options: ['top', 'bottom', 'left', 'right', 'top-start', 'bottom-start'],
      description: 'Where the tooltip opens, relative to its target.',
      table: { type: { summary: "TooltipProps['position']" }, defaultValue: { summary: "'top'" } },
    },
    withArrow: {
      control: { type: 'boolean' },
      description: 'Shows an arrow that points to the target.',
      table: { defaultValue: { summary: 'false' } },
    },
    shadow: {
      control: { type: 'select' },
      options: ['xs', 'sm', 'md', 'lg', 'xl'],
      description: 'Drop shadow of the panel.',
      table: { type: { summary: 'MantineShadow' }, defaultValue: { summary: "'lg'" } },
    },
    multiline: {
      control: { type: 'boolean' },
      description: 'Wraps long text. Set a width with `w` too.',
      table: { defaultValue: { summary: 'false' } },
    },
    opened: {
      control: { type: 'boolean' },
      description: 'Keeps the tooltip open. Used here to show it; in the product it opens on hover and focus.',
    },
    openDelay: {
      control: { type: 'number' },
      description: 'Delay in ms before the tooltip opens.',
      table: { defaultValue: { summary: '0' } },
    },
    withinPortal: {
      control: false,
      description: 'Renders the tooltip in a portal, so a parent with hidden overflow can’t cut it off.',
      table: { defaultValue: { summary: 'true' } },
    },
    children: { table: { disable: true } },
  },
  // Without a portal, the open tooltips scroll with their story on the docs page.
  args: { label: 'Edit stream', opened: true, withinPortal: false },
} satisfies Meta<typeof Tooltip>;

export default meta;
type Story = StoryObj<typeof meta>;

/** A tooltip names or explains its target. It opens on hover and keyboard focus. */
export const Default: Story = {
  render: (args) => (
    <Tooltip {...args}>
      <Button variant="light">Edit</Button>
    </Tooltip>
  ),
};

/** The arrow points to a small target, e.g. an icon in a table cell. */
export const WithArrow: Story = {
  name: 'With Arrow',
  args: { label: 'Archiving is enabled', withArrow: true, position: 'right' },
  render: (args) => (
    <Tooltip {...args}>
      <Icon name="archive" />
    </Tooltip>
  ),
};

/** Longer text wraps with `multiline` and a fixed width. */
export const Multiline: Story = {
  args: {
    label: 'Select at least one entity and one of its dependencies to create a content pack.',
    multiline: true,
    w: 280,
    withArrow: true,
    position: 'right',
  },
  render: (args) => (
    <Tooltip {...args}>
      <Icon name="info" />
    </Tooltip>
  ),
};

/** An IconButton shows its `title` as a tooltip, with a delay of 750ms. Hover it to see the tooltip. */
export const IconButtonTitle: Story = {
  name: 'IconButton Title',
  parameters: { controls: { disable: true } },
  render: () => <IconButton name="edit" title="Edit stream" />,
};
