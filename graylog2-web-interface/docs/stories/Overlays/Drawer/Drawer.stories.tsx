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

import { Button } from 'components/bootstrap';
import Drawer from 'components/common/Drawer';
import DefinitionList from 'components/common/DefinitionList';

const noop = () => {};

type DrawerSize = 'xs' | 'sm' | 'md' | 'lg' | 'xl';
type DrawerPosition = 'left' | 'right' | 'top' | 'bottom';

type StoryArgs = React.ComponentProps<typeof Drawer> & {
  size?: DrawerSize;
  position?: DrawerPosition;
};

const meta = {
  title: 'Components/Overlays/Drawer',
  component: Drawer,
  parameters: {
    layout: 'padded',
    docs: { source: { type: 'dynamic' } },
  },
  argTypes: {
    title: { control: 'text', description: 'Shown in the header. Long titles are cut off with an ellipsis.' },
    size: {
      control: { type: 'select' },
      options: ['xs', 'sm', 'md', 'lg', 'xl'],
      description: 'Width of the drawer: `xs` 320px, `sm` 380px, `md` 440px, `lg` 620px, `xl` 780px.',
      table: { type: { summary: "'xs' | 'sm' | 'md' | 'lg' | 'xl' | number" }, defaultValue: { summary: 'md' } },
    },
    position: {
      control: { type: 'select' },
      options: ['right', 'left', 'top', 'bottom'],
      description: 'Side the drawer slides in from.',
      table: { defaultValue: { summary: 'right' } },
    },
    double: {
      control: 'boolean',
      description: 'Doubles the width of the drawer, for wide content like tables.',
      table: { defaultValue: { summary: 'false' } },
    },
    onClose: {
      control: false,
      description:
        'Called after the drawer slid out, by the close button, Esc or a click on the overlay. Unmount the drawer here.',
    },
    closeOnClickOutside: {
      control: 'boolean',
      description: 'Closes the drawer with a click on the overlay.',
      table: { defaultValue: { summary: 'true' } },
    },
    withOverlay: { control: false, description: 'Shows the dark overlay behind the drawer.' },
    children: { table: { disable: true } },
    opened: { table: { disable: true } },
    offset: { table: { disable: true } },
    zIndex: { table: { disable: true } },
    overlayProps: { table: { disable: true } },
    transitionProps: { table: { disable: true } },
    styles: { table: { disable: true } },
    lockScroll: { table: { disable: true } },
    parentSize: { table: { disable: true } },
    level: { table: { disable: true } },
    parentPosition: { table: { disable: true } },
  },
  args: {
    title: 'Firewall events',
    size: 'md',
    position: 'right',
    double: false,
    closeOnClickOutside: true,
    onClose: noop,
  },
} satisfies Meta<StoryArgs>;

export default meta;
type Story = StoryObj<typeof meta>;

const StreamDetails = () => (
  <DefinitionList>
    <dt>Description</dt>
    <dd>Events from the perimeter firewalls</dd>
    <dt>Index set</dt>
    <dd>Security</dd>
    <dt>Status</dt>
    <dd>Running</dd>
    <dt>Throughput</dt>
    <dd>1,240 msg/s</dd>
  </DefinitionList>
);

// The drawer opens when it mounts. Its onClose unmounts it again.
const DrawerStory = ({ title, size = 'md', position = 'right', double, closeOnClickOutside }: StoryArgs) => {
  const [show, setShow] = useState(false);

  return (
    <>
      <Button onClick={() => setShow(true)}>Show details</Button>
      {show && (
        <Drawer
          title={title}
          size={size}
          position={position}
          double={double}
          closeOnClickOutside={closeOnClickOutside}
          onClose={() => setShow(false)}>
          <StreamDetails />
        </Drawer>
      )}
    </>
  );
};

/** Shows the details of a stream next to the list. Click the button to open the drawer. */
export const Default: Story = {
  render: (args) => <DrawerStory {...args} />,
};

/** `double` doubles the width, for wide content. */
export const Double: Story = {
  args: { double: true, title: 'Throughput of Firewall events' },
  parameters: { controls: { disable: true } },
  render: (args) => <DrawerStory {...args} />,
};
