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
import { useState } from 'react';
import type { Meta, StoryObj } from '@storybook/react-webpack5';

import { ListGroup, ListGroupItem } from 'components/bootstrap';

import ListGroupStatesSpec from './ListGroupSpecs';

const meta = {
  title: 'Components/Data Display/ListGroup',
  component: ListGroup,
  parameters: { layout: 'padded' },
  argTypes: {
    'aria-label': { control: 'text', description: 'Accessible name of the list.' },
    componentClass: {
      control: false,
      description: "Element to render instead of `ul`, e.g. `div` when the items aren't list items.",
    },
    bsClass: { table: { disable: true } },
    children: { table: { disable: true } },
    className: { table: { disable: true } },
    'data-testid': { table: { disable: true } },
    style: { table: { disable: true } },
  },
  args: { 'aria-label': 'Recent activity' },
} satisfies Meta<typeof ListGroup>;

export default meta;
type Story = StoryObj<typeof meta>;

/** A static list, e.g. the recent activity on the welcome page. */
export const Default: Story = {
  render: (args) => (
    <ListGroup {...args}>
      <ListGroupItem>Stream &quot;Firewall&quot; was created</ListGroupItem>
      <ListGroupItem>Dashboard &quot;Overview&quot; was updated</ListGroupItem>
      <ListGroupItem>Input &quot;Syslog UDP&quot; was started</ListGroupItem>
    </ListGroup>
  ),
};

const TABS = ['Overview', 'Errors', 'Traffic'];

/** Clickable items with an active and a disabled one, like the "Move to tab" modal. */
export const Selectable: Story = {
  parameters: { controls: { disable: true } },
  render: function Render() {
    const [selected, setSelected] = useState('Errors');

    return (
      <ListGroup aria-label="Tabs">
        {TABS.map((tab) => (
          <ListGroupItem
            key={tab}
            active={tab === selected}
            disabled={tab === 'Overview'}
            onClick={() => setSelected(tab)}>
            {tab === 'Overview' ? `${tab} (current tab)` : tab}
          </ListGroupItem>
        ))}
      </ListGroup>
    );
  },
};

/** An item with a `header` above its text. */
export const WithHeader: Story = {
  name: 'With header',
  parameters: { controls: { disable: true } },
  render: () => (
    <ListGroup aria-label="Content pack releases">
      <ListGroupItem header="Version 2.1">Adds the firewall dashboard.</ListGroupItem>
      <ListGroupItem header="Version 2.0">Splits the streams by source.</ListGroupItem>
    </ListGroup>
  ),
};

export const States: Story = {
  parameters: { controls: { disable: true } },
  render: () => <ListGroupStatesSpec />,
};
