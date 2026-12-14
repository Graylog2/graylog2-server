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

import { RelativeTime, Timestamp } from 'components/common';
import DefinitionList from 'components/common/DefinitionList';
import UserDateTimeProvider from 'contexts/UserDateTimeProvider';
import { DATE_TIME_FORMATS } from 'util/DateTime';
import type { DateTimeFormats } from 'util/DateTime';

// The time zone of the examples. In the product, Timestamp uses the time zone of the current user.
const STORY_TIMEZONE = 'Europe/Berlin';
const DATE_TIME = '2026-12-08T14:32:05.123Z';
const MINUTE = 60 * 1000;

// Formats that users see. The internal formats are for the API.
const DISPLAY_FORMATS: Array<DateTimeFormats> = [
  'default',
  'complete',
  'withTz',
  'readable',
  'shortReadable',
  'date',
  'hourAndMinute',
  'dateHourAndMinute',
];

const meta = {
  title: 'Components/Data Display/Timestamp',
  component: Timestamp,
  parameters: { layout: 'padded' },
  decorators: [
    (Story) => (
      <UserDateTimeProvider tz={STORY_TIMEZONE}>
        <Story />
      </UserDateTimeProvider>
    ),
  ],
  argTypes: {
    dateTime: {
      control: 'text',
      description: 'The date and time, as an ISO 8601 string, a number, a `Date` or a Moment object.',
    },
    format: {
      control: { type: 'select' },
      options: DISPLAY_FORMATS,
      description: 'One of the formats of `util/DateTime`.',
      table: { defaultValue: { summary: 'default' } },
    },
    tz: {
      control: 'text',
      description: "Shows the time in this time zone instead of the user's, e.g. `UTC`.",
    },
    render: { table: { disable: true } },
    field: { table: { disable: true } },
    className: { table: { disable: true } },
  },
  args: { dateTime: DATE_TIME, format: 'default' },
} satisfies Meta<typeof Timestamp>;

export default meta;
type Story = StoryObj<typeof meta>;

/** A date and time in the user's time zone. Hover it to see it in UTC. */
export const Default: Story = {};

/** The formats users see, for the same date and time. */
export const Formats: Story = {
  parameters: { controls: { disable: true } },
  render: () => (
    <DefinitionList>
      {DISPLAY_FORMATS.map((format) => (
        <React.Fragment key={format}>
          <dt>
            <code>{format}</code> ({DATE_TIME_FORMATS[format]})
          </dt>
          <dd>
            <Timestamp dateTime={DATE_TIME} format={format} />
          </dd>
        </React.Fragment>
      ))}
    </DefinitionList>
  ),
};

/** `RelativeTime` shows how long ago something happened. */
export const Relative: Story = {
  parameters: { controls: { disable: true } },
  render: () => (
    <DefinitionList>
      <dt>Last seen</dt>
      <dd>
        <RelativeTime dateTime={new Date(Date.now() - 5 * MINUTE)} />
      </dd>
      <dt>Created</dt>
      <dd>
        <RelativeTime dateTime={new Date(Date.now() - 3 * 24 * 60 * MINUTE)} />
      </dd>
      <dt>Uptime</dt>
      <dd>
        <RelativeTime dateTime={new Date(Date.now() - 12 * 24 * 60 * MINUTE)} withoutSuffix />
      </dd>
    </DefinitionList>
  ),
};
