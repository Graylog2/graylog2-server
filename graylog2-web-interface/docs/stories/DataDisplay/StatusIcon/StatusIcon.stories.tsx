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

import StatusIcon from 'components/common/StatusIcon';
import DefinitionList from 'components/common/DefinitionList';

const meta = {
  title: 'Components/Data Display/StatusIcon',
  component: StatusIcon,
  parameters: { layout: 'padded' },
  argTypes: {
    active: {
      control: 'boolean',
      description: 'Shows a green check for yes, and a cross in the text color for no.',
    },
    className: { table: { disable: true } },
  },
  args: { active: true },
} satisfies Meta<typeof StatusIcon>;

export default meta;
type Story = StoryObj<typeof meta>;

/** A check for yes, a cross for no. */
export const Default: Story = {};

/** Shows the settings of an input on its review step, as in the AWS integrations. */
export const InASummary: Story = {
  name: 'In a Summary',
  parameters: { controls: { disable: true } },
  render: () => (
    <DefinitionList>
      <dt>Enable throttling</dt>
      <dd>
        <StatusIcon active />
      </dd>
      <dt>Add stream prefix</dt>
      <dd>
        <StatusIcon active={false} />
      </dd>
      <dt>Store full message</dt>
      <dd>
        <StatusIcon active />
      </dd>
    </DefinitionList>
  ),
};
