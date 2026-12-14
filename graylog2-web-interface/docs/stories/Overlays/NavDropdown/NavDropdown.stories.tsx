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

import { MenuItem, Nav, Navbar, NavDropdown } from 'components/bootstrap';
import { Icon } from 'components/common';

// The navigation bar around the dropdowns, with room below it for the open menu.
const Stage = styled.div`
  min-height: 280px;
`;

// Fills the bar, so the spacer can push the header menus to the right.
const FullWidthNav = styled(Nav)`
  flex: 1;
`;

const Spacer = styled.li`
  flex: 1;
`;

const meta = {
  title: 'Components/Overlays/NavDropdown',
  component: NavDropdown,
  parameters: {
    layout: 'fullscreen',
  },
  decorators: [
    (Story) => (
      <Stage>
        <Navbar>
          <FullWidthNav>
            <Story />
          </FullWidthNav>
        </Navbar>
      </Stage>
    ),
  ],
  argTypes: {
    title: {
      control: { type: 'text' },
      description: 'Text or icon of the navigation item that opens the menu.',
      table: { type: { summary: 'React.ReactNode' } },
    },
    noCaret: {
      control: { type: 'boolean' },
      description: 'Hides the caret. Icon-only items in the header don’t show one.',
      table: { defaultValue: { summary: 'false' } },
    },
    hoverTitle: {
      control: { type: 'text' },
      description: 'Tooltip and accessible name. Required when the title is an icon.',
    },
    inactiveTitle: {
      control: { type: 'text' },
      description:
        'Title the item shows while none of its pages is open. When the title differs, e.g. because it names the open page, the item shows the active line.',
    },
    Badge: { table: { disable: true } },
    children: { table: { disable: true } },
  },
  args: { title: 'System', noCaret: false },
} satisfies Meta<typeof NavDropdown>;

export default meta;
type Story = StoryObj<typeof meta>;

/** A navigation item with a text title. Click it to open the menu. */
export const Default: Story = {
  render: (args) => (
    <NavDropdown {...args}>
      <MenuItem>Overview</MenuItem>
      <MenuItem>Configurations</MenuItem>
      <MenuItem>Nodes</MenuItem>
      <MenuItem>Inputs</MenuItem>
      <MenuItem>Outputs</MenuItem>
    </NavDropdown>
  ),
};

/** The item names the open page and shows the active line, like "System / Nodes" in the main navigation. */
export const Active: Story = {
  parameters: { controls: { disable: true } },
  render: () => (
    <NavDropdown title="System / Nodes" inactiveTitle="System">
      <MenuItem>Overview</MenuItem>
      <MenuItem>Nodes</MenuItem>
    </NavDropdown>
  ),
};

/** The help and user menus on the right of the header show an icon without a caret. */
export const HeaderMenus: Story = {
  name: 'Header Menus',
  parameters: { controls: { disable: true } },
  render: () => (
    <>
      <Spacer />
      <NavDropdown title={<Icon name="help" size="lg" />} hoverTitle="Help" noCaret>
        <MenuItem component="a" href="https://go2docs.graylog.org" target="_blank" icon="open_in_new">
          Documentation
        </MenuItem>
        <MenuItem>Keyboard shortcuts</MenuItem>
      </NavDropdown>
      <NavDropdown title={<Icon name="person" size="lg" />} hoverTitle="User menu for Jane Doe" noCaret>
        <MenuItem header>Jane Doe</MenuItem>
        <MenuItem divider />
        <MenuItem>Edit profile</MenuItem>
        <MenuItem icon="logout">Log out</MenuItem>
      </NavDropdown>
    </>
  ),
};
