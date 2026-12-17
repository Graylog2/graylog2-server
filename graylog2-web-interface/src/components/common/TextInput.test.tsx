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
import { render, screen } from 'wrappedTestingLibrary';

import TextInput from './TextInput';

describe('TextInput', () => {
  it('keeps a passed aria-describedby and aria-invalid', async () => {
    render(
      <>
        <TextInput aria-label="Name" aria-describedby="name-help" aria-invalid />
        <span id="name-help">Help text</span>
      </>,
    );

    const field = await screen.findByRole('textbox', { name: 'Name' });

    expect(field).toHaveAccessibleDescription('Help text');
    expect(field).toHaveAttribute('aria-invalid', 'true');
  });
});
