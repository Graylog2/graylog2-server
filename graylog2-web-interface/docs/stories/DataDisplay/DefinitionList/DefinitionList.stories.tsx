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

import DefinitionList from 'components/common/DefinitionList';

const meta = {
  title: 'Components/Data Display/DefinitionList',
  component: DefinitionList,
  parameters: { layout: 'padded' },
  argTypes: {
    striped: {
      control: 'boolean',
      description: 'Alternates the background of entries. Turn it off inside striped containers, like a table cell.',
      table: { defaultValue: { summary: 'true' } },
    },
    children: { control: false, description: 'Pairs of `dt` (label) and `dd` (value) elements.' },
  },
  args: { striped: true },
} satisfies Meta<typeof DefinitionList>;

export default meta;
type Story = StoryObj<typeof meta>;

const Details = () => (
  <>
    <dt>Hostname</dt>
    <dd>web-01.example.org</dd>
    <dt>IP address</dt>
    <dd>192.168.1.24</dd>
    <dt>Operating system</dt>
    <dd>Ubuntu 24.04</dd>
    <dt>Owner</dt>
    <dd>Platform team</dd>
  </>
);

/** The details of an asset. Resize the canvas below 500px to see the stacked layout. */
export const Default: Story = {
  render: (args) => (
    <DefinitionList {...args}>
      <Details />
    </DefinitionList>
  ),
};

/** Below 500px, labels sit above their values. */
export const Narrow: Story = {
  parameters: { controls: { disable: true } },
  render: () => (
    <div style={{ width: 300 }}>
      <DefinitionList>
        <Details />
      </DefinitionList>
    </div>
  ),
};

/** A value can hold another DefinitionList, which takes the full width with a line on its left. */
export const Nested: Story = {
  parameters: { controls: { disable: true } },
  render: () => (
    <DefinitionList>
      <dt>Event</dt>
      <dd>Failed logins</dd>
      <dt>Fields</dt>
      <dd>
        <DefinitionList striped={false}>
          <dt>username</dt>
          <dd>admin</dd>
          <dt>source_ip</dt>
          <dd>203.0.113.7</dd>
        </DefinitionList>
      </dd>
    </DefinitionList>
  ),
};
