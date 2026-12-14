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

import { Input } from 'components/bootstrap';

import { CheckboxStatesSpec } from './CheckboxSpecs';

// The playground checkbox has the width of a form column.
const Column = styled.div`
  max-width: 360px;
`;

const meta = {
  title: 'Components/Inputs/Checkbox',
  component: Input,
  parameters: {
    layout: 'padded',
  },
  decorators: [
    (Story) => (
      <Column>
        <Story />
      </Column>
    ),
  ],
  argTypes: {
    type: { control: false, description: 'Always `checkbox`.', table: { type: { summary: "'checkbox'" } } },
    id: { control: false, description: 'Connects the label to the checkbox. Also the default `name`.' },
    label: {
      control: 'text',
      description: 'The option, to the right of the box. Sentence case.',
      table: { type: { summary: 'string | ReactElement' } },
    },
    defaultChecked: { control: 'boolean', description: 'Checked on first render, for uncontrolled checkboxes.' },
    checked: { control: false, description: 'Checked state, for controlled checkboxes.' },
    help: {
      control: 'text',
      description: 'Explains the option, below it.',
      table: { type: { summary: 'string | ReactElement' } },
    },
    error: {
      control: 'text',
      description: 'Says what is wrong and how to fix it.',
      table: { type: { summary: 'string | ReactElement' } },
    },
    disabled: { control: 'boolean' },
    onChange: { control: false, table: { type: { summary: '(event) => void' } } },
    placeholder: { table: { disable: true } },
    required: { table: { disable: true } },
    addonAfter: { table: { disable: true } },
    buttonAfter: { table: { disable: true } },
    bsStyle: { table: { disable: true } },
    bsSize: { table: { disable: true } },
    value: { table: { disable: true } },
    children: { table: { disable: true } },
    labelClassName: { table: { disable: true } },
    formGroupClassName: { table: { disable: true } },
    inputDescClassName: { table: { disable: true } },
    wrapperClassName: { table: { disable: true } },
    wrapperAttributes: { table: { disable: true } },
  },
  args: {
    id: 'checkbox-playground',
    type: 'checkbox',
    label: 'Remove matches from default stream',
    help: 'Messages only show up in this stream.',
    error: '',
    defaultChecked: false,
    disabled: false,
  },
} satisfies Meta<typeof Input>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};

// ─── Specs ─────────────────────────────────────────────────────────────────

const SPEC_PARAMETERS = { controls: { disable: true }, layout: 'padded' };
const NO_COLUMN = [(Story: React.ComponentType) => <Story />];

export const States: Story = {
  parameters: SPEC_PARAMETERS,
  decorators: NO_COLUMN,
  render: () => <CheckboxStatesSpec />,
};

// Several related options under one label: an Input without a type renders the group label and help.
export const Group: Story = {
  parameters: { controls: { disable: true } },
  render: () => (
    <Input id="checkbox-group" label="Notify on" help="Choose at least one event.">
      <Input id="checkbox-group-created" type="checkbox" label="Created" defaultChecked formGroupClassName="" />
      <Input id="checkbox-group-updated" type="checkbox" label="Updated" formGroupClassName="" />
      <Input id="checkbox-group-deleted" type="checkbox" label="Deleted" defaultChecked formGroupClassName="" />
    </Input>
  ),
};
