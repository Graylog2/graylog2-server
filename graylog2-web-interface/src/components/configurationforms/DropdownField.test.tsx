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

import React from 'react';
import { screen, render, waitFor } from 'wrappedTestingLibrary';

import { dropdownField } from 'fixtures/configurationforms';
import selectEvent from 'helpers/selectEvent';

import DropdownField from './DropdownField';

describe('<DropdownField>', () => {
  const SUT = (props: Partial<React.ComponentProps<typeof DropdownField>>) => (
    <DropdownField
      field={dropdownField}
      onChange={() => {}}
      title="example_dropdown_field"
      typeName="dropdown"
      autoFocus={false}
      {...props}
    />
  );

  afterEach(() => {
    jest.resetAllMocks();
  });

  it('should render a field with a value', async () => {
    render(<SUT value="dos" />);

    await screen.findByText(`${dropdownField.human_name} (optional)`);
    await screen.findByText('two');
  });

  it('should render a placeholder', async () => {
    render(<SUT addPlaceholder />);

    await screen.findByText(`Select ${dropdownField.human_name}`);
  });

  it('should display options from attributes', async () => {
    render(<SUT />);

    await selectEvent.assertOptionExists(dropdownField.human_name, ['one', 'two']);
  });

  it('should call onChange when value changes', async () => {
    const updateFunction = jest.fn();

    render(<SUT onChange={updateFunction} />);

    await selectEvent.chooseOption(dropdownField.human_name, 'two');

    await waitFor(() => expect(updateFunction).toHaveBeenCalledWith('example_dropdown_field', 'dos'));
  });
});
