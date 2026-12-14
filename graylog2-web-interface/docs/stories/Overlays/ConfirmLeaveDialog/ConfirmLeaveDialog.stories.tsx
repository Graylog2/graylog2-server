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
import { createMemoryRouter, RouterProvider } from 'react-router-dom';

import { Input } from 'components/bootstrap';
import { ConfirmLeaveDialog, Link } from 'components/common';

// Paths of the in-memory router of this story, not of the app, so they don't need the app path prefix.
const STREAMS_PATH = '/streams';
const EDIT_PATH = '/streams/edit';

const QUESTION = 'Do you really want to leave? Your changes will be lost.';

const EditStream = () => {
  const [title, setTitle] = useState('Firewall');
  const isDirty = title !== 'Firewall';

  return (
    <div>
      {isDirty && <ConfirmLeaveDialog question={QUESTION} />}
      <Input
        id="stream-title"
        type="text"
        label="Title"
        value={title}
        onChange={(event) => setTitle(event.target.value)}
        help="Change the title, then go back to the streams."
      />
      <Link to={STREAMS_PATH}>Back to streams</Link>
    </div>
  );
};

const Streams = () => (
  <div>
    <p>You left the form.</p>
    <Link to={EDIT_PATH}>Edit the stream again</Link>
  </div>
);

const LeaveExample = () => {
  const [router] = useState(() =>
    createMemoryRouter(
      [
        { path: EDIT_PATH, element: <EditStream /> },
        { path: STREAMS_PATH, element: <Streams /> },
      ],
      { initialEntries: [EDIT_PATH] },
    ),
  );

  return <RouterProvider router={router} />;
};

const meta = {
  title: 'Components/Overlays/ConfirmLeaveDialog',
  component: ConfirmLeaveDialog,
  parameters: { layout: 'padded' },
  argTypes: {
    question: {
      control: 'text',
      description: 'The question of the browser dialog.',
      table: { defaultValue: { summary: "'Are you sure?'" } },
    },
    ignoredRoutes: {
      control: false,
      description: 'Paths users can go to without the question, e.g. the next step of a wizard.',
    },
  },
} satisfies Meta<typeof ConfirmLeaveDialog>;

export default meta;
type Story = StoryObj<typeof meta>;

/** Change the title, then click "Back to streams". */
export const Default: Story = {
  parameters: { controls: { disable: true } },
  render: () => <LeaveExample />,
};
