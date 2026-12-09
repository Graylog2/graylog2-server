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
import { render, screen, waitFor } from 'wrappedTestingLibrary';

import selectEvent from 'helpers/selectEvent';

import ValidatedSelect from './ValidatedSelect';

const options = [
  { label: 'EU (Frankfurt)', value: 'eu-central-1' },
  { label: 'US East (Ohio)', value: 'us-east-2' },
];

describe('<ValidatedSelect>', () => {
  it('passes the chosen value as a change event of the field', async () => {
    const onChange = jest.fn();

    render(<ValidatedSelect id="awsRegion" label="AWS Region" options={options} onChange={onChange} />);

    await selectEvent.chooseOption('AWS Region', 'US East (Ohio)');

    await waitFor(() => expect(onChange).toHaveBeenCalledWith({ target: { name: 'awsRegion', value: 'us-east-2' } }));
  });

  it('shows the field error', async () => {
    render(
      <ValidatedSelect
        id="awsRegion"
        label="AWS Region"
        options={options}
        onChange={jest.fn()}
        fieldData={{ dirty: true, error: 'A value is required.', value: '' }}
      />,
    );

    await screen.findByText('A value is required.');
  });
});
