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

import { Button } from 'components/bootstrap';
import EmptyEntity from 'components/common/EmptyEntity';
import NoEntitiesExist from 'components/common/NoEntitiesExist';
import NoSearchResult from 'components/common/NoSearchResult';

const meta = {
  title: 'Components/Feedback/Empty States',
  component: EmptyEntity,
  parameters: { layout: 'padded' },
  argTypes: {
    title: {
      control: 'text',
      description: 'Headline of the empty state.',
      table: { defaultValue: { summary: 'Looks like there is nothing here, yet!' } },
    },
    children: { control: false, description: 'Explains the entity, with a way to create the first one.' },
  },
  args: { title: 'No Event Notifications Yet', children: null },
} satisfies Meta<typeof EmptyEntity>;

export default meta;
type Story = StoryObj<typeof meta>;

/** The first visit to a page without any entities: explains them and offers to create the first one. */
export const Default: Story = {
  name: 'EmptyEntity',
  render: ({ title }) => (
    <EmptyEntity title={title}>
      <p>
        Event Notifications alert you when an Event occurs, e.g. by email or in Slack. You can also use them to forward
        Events to other systems.
      </p>
      <Button bsStyle="primary">Create event notification</Button>
    </EmptyEntity>
  ),
};

/** A list or section without any entities yet, where a short message is enough. */
export const NoEntities: Story = {
  name: 'NoEntitiesExist',
  parameters: { controls: { disable: true } },
  render: () => <NoEntitiesExist>No recent activity.</NoEntitiesExist>,
};

/** A search or filter that matched nothing. */
export const NoResults: Story = {
  name: 'NoSearchResult',
  parameters: { controls: { disable: true } },
  render: () => <NoSearchResult>No streams have been found.</NoSearchResult>,
};
