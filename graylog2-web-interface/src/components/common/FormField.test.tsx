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
import { render, screen } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import { Button } from 'components/bootstrap';

import FormField from './FormField';

describe('FormField', () => {
  it('renders a button after the input if buttonAfter is passed', async () => {
    render(<FormField id="inputWithButton" type="text" buttonAfter={<Button />} />);

    await screen.findByRole('button');
  });

  it('renders a addon after the input if addonAfter is passed', async () => {
    render(<FormField id="inputWithAddon" type="text" addonAfter=".00" />);
    await screen.findByText('.00');
  });

  it('renders a checkbox addon after the input if addonAfter is passed', async () => {
    render(
      <FormField
        id="inputWithCheckboxAddon"
        type="text"
        addonAfter={<input id="addonCheckbox" type="checkbox" aria-label="..." />}
      />,
    );

    await screen.findByRole('checkbox');
  });

  it('renders input w/ `name` attribute w/o setting prop', async () => {
    render(<FormField id="inputWithoutNameProp" type="text" />);

    expect(await screen.findByRole('textbox')).toHaveProperty('name', 'inputWithoutNameProp');
  });

  it('renders input w/ `name` attribute w/ setting prop', async () => {
    render(<FormField id="inputWithoutNameProp" name="inputWithNameProp" type="text" />);

    expect(await screen.findByRole('textbox')).toHaveProperty('name', 'inputWithNameProp');
  });

  it('renders input w/ provided error', async () => {
    render(<FormField id="inputWithError" type="text" error="The error message" />);

    await screen.findByText('The error message');
  });

  it('renders input w/ provided help', async () => {
    render(<FormField id="inputWithHelp" type="text" help="The help text" />);

    await screen.findByText('The help text');
  });

  it('renders input w/ provided help and error', async () => {
    render(<FormField id="inputWithHelp" type="text" help="The help text" error="The error message" />);

    await screen.findByText('The error message');
    await screen.findByText('The help text');
  });

  it('exposes the checkbox DOM state through `getChecked()`', async () => {
    const inputRef = React.createRef<FormField>();
    render(<FormField ref={inputRef} id="checkboxInput" type="checkbox" label="Toggle" defaultChecked />);

    const checkbox = await screen.findByRole('checkbox');

    expect(inputRef.current.getChecked()).toBe(true);

    await userEvent.click(checkbox);

    expect(inputRef.current.getChecked()).toBe(false);
  });
});
