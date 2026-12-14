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

import Accordion from 'components/common/Accordion';
import AccordionItem from 'components/common/AccordionItem';

const meta = {
  title: 'Components/Data Display/Accordion',
  component: Accordion,
  parameters: { layout: 'padded' },
  argTypes: {
    id: { control: false, description: 'Id of the accordion.' },
    defaultActiveKey: {
      control: false,
      description: 'Key of the item that is open at first, when the accordion manages its state itself.',
    },
    activeKey: {
      control: false,
      description: 'Key of the open item, when you manage the state. `null` closes all items.',
    },
    onSelect: {
      control: false,
      description: 'Called with the key of the item users open, or `null` when they close it.',
    },
    children: { control: false, description: '`AccordionItem`s.' },
    className: { table: { disable: true } },
    'data-testid': { table: { disable: true } },
  },
  args: { id: 'accordion-default' },
} satisfies Meta<typeof Accordion>;

export default meta;
type Story = StoryObj<typeof meta>;

/** One item is open at a time. Click a title to open its item and close the other one. */
export const Default: Story = {
  render: (args) => (
    <Accordion {...args} defaultActiveKey="server-connection-check">
      <AccordionItem id="server-connection-check" name="Server connection check">
        Checks whether Graylog can connect to the server with the configured host, port and credentials.
      </AccordionItem>
      <AccordionItem id="user-login-test" name="User login test">
        Signs in a test user, to check the user search settings.
      </AccordionItem>
      <AccordionItem id="group-sync" name="Group synchronization" disabled>
        Available after the user login test succeeded.
      </AccordionItem>
    </Accordion>
  ),
};

const ControlledStory = () => {
  const [activeKey, setActiveKey] = useState<string | null>('step-1');

  return (
    <Accordion id="accordion-controlled" activeKey={activeKey} onSelect={setActiveKey}>
      <AccordionItem id="step-1" name="1. Check compatibility">
        Checks whether the Data Nodes can take over the existing indices.
      </AccordionItem>
      <AccordionItem id="step-2" name="2. Configure certificates">
        Creates the certificates the Data Nodes use to talk to each other.
      </AccordionItem>
      <AccordionItem id="step-3" name="3. Migrate">
        Moves the indices to the Data Nodes.
      </AccordionItem>
    </Accordion>
  );
};

/** With `activeKey` and `onSelect`, the page decides which item is open, e.g. the current step of a migration. */
export const Controlled: Story = {
  parameters: { controls: { disable: true }, docs: { source: { type: 'dynamic' } } },
  render: () => <ControlledStory />,
};
