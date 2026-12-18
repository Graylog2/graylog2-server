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

import { RadioStatesSpec } from './RadioSpecs';

// The playground group has the width of a form column.
const Column = styled.div`
  max-width: 360px;
`;

type PlaygroundProps = {
  label: string;
  help: string;
  error: string;
  disabled: boolean;
};

// A radio group: an Input without a type renders the group label, help and error, one Input per option.
const RadioGroup = ({ label, help, error, disabled }: PlaygroundProps) => (
  <Input id="radio-playground" label={label} help={help} error={error}>
    <Input
      id="radio-playground-all"
      name="radio-playground"
      type="radio"
      label="Match all rules"
      defaultChecked
      disabled={disabled}
      formGroupClassName=""
    />
    <Input
      id="radio-playground-any"
      name="radio-playground"
      type="radio"
      label="Match any rule"
      disabled={disabled}
      formGroupClassName=""
    />
  </Input>
);

const meta = {
  title: 'Components/Inputs/Radio',
  component: RadioGroup,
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
    label: { control: 'text', description: 'The group label, above the options. Sentence case.' },
    help: { control: 'text', description: 'Explains the choice, below the options.' },
    error: { control: 'text', description: 'Says what is wrong and how to fix it.' },
    disabled: { control: 'boolean', description: 'Disables every option of the group.' },
  },
  args: {
    label: 'Matching type',
    help: 'Messages must match every rule of the stream.',
    error: '',
    disabled: false,
  },
} satisfies Meta<typeof RadioGroup>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};

// ─── Specs ─────────────────────────────────────────────────────────────────

const SPEC_PARAMETERS = { controls: { disable: true }, layout: 'padded' };
const NO_COLUMN = [(Story: React.ComponentType) => <Story />];

export const States: Story = { parameters: SPEC_PARAMETERS, decorators: NO_COLUMN, render: () => <RadioStatesSpec /> };
