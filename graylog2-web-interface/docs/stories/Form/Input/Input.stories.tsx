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

import { InputStatesSpec, InputTypesSpec } from './InputSpecs';

// The playground field has the width of a form column.
const Column = styled.div`
  max-width: 360px;
`;

const TYPES = ['text', 'password', 'email', 'number', 'tel', 'textarea'] as const;

const meta = {
  title: 'Components/Inputs/Input',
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
    type: {
      control: { type: 'select' },
      options: TYPES,
      description:
        'The kind of field: `text`, `password`, `email`, `number`, `tel`, `file`, `textarea`, `select`, `checkbox` or `radio`, see the Checkbox and Radio pages for the last two. Without a type, Input renders its children with the label, help and error.',
      table: { type: { summary: 'string' } },
    },
    id: { control: false, description: 'Connects the label to the field. Also the default `name`.' },
    label: {
      control: 'text',
      description: 'Sentence case. Required fields get the `RequiredMarker` automatically.',
      table: { type: { summary: 'string | ReactElement' } },
    },
    placeholder: { control: 'text', description: 'An example value, e.g. "e.g. Firewall logs". Never the label.' },
    help: {
      control: 'text',
      description: 'Explains the field, below it.',
      table: { type: { summary: 'string | ReactElement' } },
    },
    error: {
      control: 'text',
      description: 'Says what is wrong and how to fix it. Shown above the help text, in the danger color.',
      table: { type: { summary: 'string | ReactElement' } },
    },
    disabled: { control: 'boolean' },
    required: {
      control: 'boolean',
      description:
        'Marks the field as required for the browser and assistive technology, and adds `RequiredMarker` to the label.',
    },
    addonAfter: {
      control: 'text',
      description: 'Text after the field, e.g. a unit.',
      table: { type: { summary: 'string | ReactElement' } },
    },
    buttonAfter: {
      control: false,
      description: 'A button after the field, for an action on its value.',
      table: { type: { summary: 'string | ReactElement' } },
    },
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
    id: 'input-playground',
    type: 'text',
    label: 'Title',
    placeholder: 'e.g. Firewall logs',
    help: 'Shown in the stream list.',
    error: '',
    disabled: false,
    required: false,
  },
} satisfies Meta<typeof Input>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};

// ─── Specs ─────────────────────────────────────────────────────────────────

const SPEC_PARAMETERS = { controls: { disable: true }, layout: 'padded' };
const NO_COLUMN = [(Story: React.ComponentType) => <Story />];

export const Types: Story = { parameters: SPEC_PARAMETERS, decorators: NO_COLUMN, render: () => <InputTypesSpec /> };

export const States: Story = { parameters: SPEC_PARAMETERS, decorators: NO_COLUMN, render: () => <InputStatesSpec /> };
