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

import { Button, DeleteMenuItem, Menu, MenuItem } from 'components/bootstrap';

// Leaves room below the button, so the open menu fits into the story canvas.
const Stage = styled.div`
  min-height: 320px;
`;

const meta = {
  title: 'Components/Overlays/Menu',
  component: Menu,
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
    position: {
      control: { type: 'select' },
      options: ['bottom-start', 'bottom', 'bottom-end', 'top-start', 'top-end', 'right-start', 'left-start'],
      description: 'Where the menu opens, relative to its target.',
      table: { type: { summary: "MenuProps['position']" }, defaultValue: { summary: "'bottom'" } },
    },
    width: { control: { type: 'number' }, description: 'Fixed menu width in px. By default the menu fits its items.' },
    closeOnItemClick: {
      control: { type: 'boolean' },
      description: 'Closes the menu when an item is clicked.',
      table: { defaultValue: { summary: 'true' } },
    },
    withinPortal: {
      control: false,
      description: 'Renders the menu in a portal, so a parent with hidden overflow can’t cut it off.',
      table: { defaultValue: { summary: 'false' } },
    },
    radius: {
      control: false,
      description: 'Corner radius of the menu, see Foundation \u2192 Spacing & Radius. Keep the default.',
      table: { type: { summary: "MenuProps['radius']" }, defaultValue: { summary: "'sm'" } },
    },
    children: { table: { disable: true } },
    keepMounted: { table: { disable: true } },
    offset: { table: { disable: true } },
    onChange: { table: { disable: true } },
    onClose: { table: { disable: true } },
    opened: { table: { disable: true } },
    portalProps: { table: { disable: true } },
    shadow: {
      control: false,
      description: 'Drop shadow of the menu, see Foundation \u2192 Shadows. Keep the default.',
      table: { type: { summary: "MenuProps['shadow']" }, defaultValue: { summary: "'md'" } },
    },
    zIndex: { table: { disable: true } },
  },
  args: { position: 'bottom-start' },
} satisfies Meta<typeof Menu>;

export default meta;
type Story = StoryObj<typeof meta>;

/** A button opens the menu. Click it to see the items. */
export const Default: Story = {
  render: (args) => (
    <Menu {...args}>
      <Menu.Target>
        <Button variant="light" rightIcon="arrow_drop_down">
          More actions
        </Button>
      </Menu.Target>
      <Menu.Dropdown>
        <MenuItem icon="edit">Edit</MenuItem>
        <MenuItem icon="content_copy">Duplicate</MenuItem>
        <MenuItem icon="download">Export</MenuItem>
        <MenuItem divider />
        <DeleteMenuItem icon="delete" />
      </Menu.Dropdown>
    </Menu>
  ),
};

/** Labels group related items. Disabled items stay visible, so users know the action exists. */
export const LabelsAndDisabledItems: Story = {
  name: 'Labels and Disabled Items',
  parameters: { controls: { disable: true } },
  render: (args) => (
    <Menu {...args} opened>
      <Menu.Target>
        <Button variant="light" rightIcon="arrow_drop_down">
          Stream actions
        </Button>
      </Menu.Target>
      <Menu.Dropdown>
        <MenuItem header>Stream</MenuItem>
        <MenuItem>Manage rules</MenuItem>
        <MenuItem>Manage outputs</MenuItem>
        <MenuItem disabled>Pause stream</MenuItem>
        <MenuItem divider />
        <MenuItem header>Sharing</MenuItem>
        <MenuItem>Share</MenuItem>
        <MenuItem icon="open_in_new">Open in new tab</MenuItem>
      </Menu.Dropdown>
    </Menu>
  ),
};
