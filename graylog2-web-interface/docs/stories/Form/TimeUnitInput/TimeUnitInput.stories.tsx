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

import TimeUnitInput from 'components/common/TimeUnitInput';

// The examples have the width of a form column.
const Column = ({ children }: React.PropsWithChildren) => <div style={{ maxWidth: 360 }}>{children}</div>;

const meta = {
  title: 'Components/Inputs/TimeUnitInput',
  component: TimeUnitInput,
  parameters: { layout: 'padded' },
  decorators: [
    (Story) => (
      <Column>
        <Story />
      </Column>
    ),
  ],
  argTypes: {
    label: { control: 'text', description: 'Label above the input.' },
    help: { control: 'text', description: 'Help text below the input.' },
    value: { control: false, description: 'The number.' },
    unit: { control: false, description: 'The unit, e.g. "SECONDS".' },
    update: {
      control: false,
      description: 'Called with the number, the unit and whether the checkbox is checked, on every change.',
    },
    units: {
      control: 'check',
      options: [
        'NANOSECONDS',
        'MICROSECONDS',
        'MILLISECONDS',
        'SECONDS',
        'MINUTES',
        'HOURS',
        'DAYS',
        'MONTHS',
        'YEARS',
      ],
      description: 'The units users can pick from.',
    },
    required: { control: 'boolean', description: 'Hides the checkbox: the setting always has a value.' },
    hideCheckbox: { control: 'boolean', description: 'Hides the checkbox without making the input required.' },
    defaultEnabled: { control: 'boolean', description: 'Checks the checkbox initially.' },
    disabled: { control: 'boolean', description: 'Disables the input, the unit and hides the checkbox.' },
    clearable: {
      control: 'boolean',
      description: 'Lets users empty the number instead of falling back to `defaultValue`.',
    },
    defaultValue: { control: false, description: 'The number used when the input is empty.' },
    enabled: { table: { disable: true } },
    labelClassName: { table: { disable: true } },
    name: { table: { disable: true } },
    pullRight: { table: { disable: true } },
    unitName: { table: { disable: true } },
    wrapperClassName: { table: { disable: true } },
  },
  args: {
    label: 'Search timeout',
    help: 'Stops searches that take longer.',
    units: ['SECONDS', 'MINUTES', 'HOURS'],
    required: true,
    hideCheckbox: false,
    defaultEnabled: false,
    disabled: false,
    clearable: false,
    update: () => {},
  },
} satisfies Meta<typeof TimeUnitInput>;

export default meta;
type Story = StoryObj<typeof meta>;

const useTimeUnit = (initialValue: number, initialUnit: string) => {
  const [state, setState] = useState({ value: initialValue, unit: initialUnit });
  const update = (value: number, unit: string) => setState({ value, unit });

  return { ...state, update };
};

/** A required duration, e.g. the search timeout. */
export const Default: Story = {
  render: function Render(args) {
    const { value, unit, update } = useTimeUnit(30, 'SECONDS');

    return <TimeUnitInput {...args} value={value} unit={unit} update={update} />;
  },
};

/** An optional setting: the checkbox turns it on and off. */
export const Optional: Story = {
  parameters: { controls: { disable: true } },
  render: function Render() {
    const { value, unit, update } = useTimeUnit(5, 'MINUTES');

    return (
      <TimeUnitInput
        label="Notifications retry period"
        help="Retries failed notifications after this time. Leave it off to retry right away."
        value={value}
        unit={unit}
        units={['SECONDS', 'MINUTES', 'HOURS']}
        update={update}
      />
    );
  },
};
