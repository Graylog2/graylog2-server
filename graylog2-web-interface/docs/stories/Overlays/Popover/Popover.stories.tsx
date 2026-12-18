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

import { Button, ButtonToolbar, Input } from 'components/bootstrap';
import { IconButton } from 'components/common';
import Popover from 'components/common/Popover';

// Leaves room around the target, so the open popover fits into the story canvas.
const Stage = styled.div`
  min-height: 280px;
`;

const meta = {
  title: 'Components/Overlays/Popover',
  component: Popover,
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
      options: ['bottom-start', 'bottom', 'bottom-end', 'top-start', 'top', 'right', 'left'],
      description: 'Where the popover opens, relative to its target.',
      table: { type: { summary: "PopoverProps['position']" }, defaultValue: { summary: "'bottom'" } },
    },
    width: { control: { type: 'number' }, description: 'Fixed popover width in px. By default it fits its content.' },
    withArrow: {
      control: { type: 'boolean' },
      description: 'Shows an arrow that points to the target.',
      table: { defaultValue: { summary: 'false' } },
    },
    withinPortal: {
      control: false,
      description: 'Renders the popover in a portal, so a parent with hidden overflow can’t cut it off.',
      table: { defaultValue: { summary: 'true' } },
    },
    opened: {
      control: false,
      description: 'Opens the popover when it is controlled, together with `onChange`.',
    },
    radius: {
      control: false,
      description: 'Corner radius of the popover, see Foundation → Spacing & Radius. Keep the default.',
      table: { type: { summary: "PopoverProps['radius']" }, defaultValue: { summary: "'sm'" } },
    },
    shadow: {
      control: false,
      description: 'Drop shadow of the popover, see Foundation → Shadows. Keep the default.',
      table: { type: { summary: "PopoverProps['shadow']" }, defaultValue: { summary: "'md'" } },
    },
    children: { table: { disable: true } },
  },
  args: { position: 'bottom-start', width: 320, withArrow: true },
} satisfies Meta<typeof Popover>;

export default meta;
type Story = StoryObj<typeof meta>;

/** A button opens the popover. The dropdown has a title and some text. Click the button to close and open it. */
export const Default: Story = {
  render: (args) => (
    <Popover {...args} defaultOpened>
      <Popover.Target>
        <Button variant="light">Show details</Button>
      </Popover.Target>
      <Popover.Dropdown title="Stream Throughput" id="popover-default">
        The stream received 1,204 messages in the last minute. Throughput is measured every 5 seconds.
      </Popover.Dropdown>
    </Popover>
  ),
};

/** A popover can hold a small form, e.g. to name a saved search or time range preset. */
export const WithForm: Story = {
  name: 'With Form',
  parameters: { controls: { disable: true } },
  render: (args) => (
    <Popover {...args} defaultOpened>
      <Popover.Target>
        <Button variant="light">Save as preset</Button>
      </Popover.Target>
      <Popover.Dropdown title="Save as Preset" id="popover-form">
        <form onSubmit={(e) => e.preventDefault()}>
          <Input id="preset-description" type="text" label="Description" placeholder="Last 7 days" />
          <ButtonToolbar>
            <Button bsStyle="primary" type="submit">
              Save preset
            </Button>
            <Button>Cancel</Button>
          </ButtonToolbar>
        </form>
      </Popover.Dropdown>
    </Popover>
  ),
};

/** Without a title, a popover shows help for a field or an action, opened from an icon button. */
export const Help: Story = {
  parameters: { controls: { disable: true } },
  args: { position: 'right' },
  render: (args) => (
    <Popover {...args} defaultOpened>
      <Popover.Target>
        <IconButton name="help" title="Help" />
      </Popover.Target>
      <Popover.Dropdown>
        Debug metrics show how long each rule of the pipeline takes. Collecting them slows down processing.
      </Popover.Dropdown>
    </Popover>
  ),
};
