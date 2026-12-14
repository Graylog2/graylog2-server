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

import { Input } from 'components/bootstrap';
import TimezoneSelect from 'components/common/TimezoneSelect';

const meta = {
  title: 'Components/Inputs/TimezoneSelect',
  component: TimezoneSelect,
  parameters: { layout: 'padded' },
  argTypes: {
    inputId: { control: false, description: 'Id of the input. Pass the id of the surrounding `Input`.' },
    value: { control: false, description: 'The time zone, e.g. "Europe/Berlin". Empty for the browser\'s time zone.' },
    onChange: { control: false, description: 'Called with the new time zone.' },
    clearable: {
      control: 'boolean',
      description: "Shows a button that clears the choice, back to the browser's time zone.",
    },
    disabled: { control: 'boolean' },
  },
  args: { clearable: false, disabled: false },
} satisfies Meta<typeof TimezoneSelect>;

export default meta;
type Story = StoryObj<typeof meta>;

/** The time zone of a notification, wrapped in an `Input` for its label and help text. */
export const Default: Story = {
  render: function Render(args) {
    const [timezone, setTimezone] = useState('Europe/Berlin');

    return (
      <div style={{ maxWidth: 360 }}>
        <Input
          id="story-time-zone"
          label="Time zone for date/time values"
          help="Time zone used for timestamps in the notification body.">
          <TimezoneSelect {...args} inputId="story-time-zone" value={timezone} onChange={setTimezone} />
        </Input>
        <p>Value: {timezone || "(browser's time zone)"}</p>
      </div>
    );
  },
};
