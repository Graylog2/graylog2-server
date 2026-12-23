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

import Icon from './Icon';

describe('Icon', () => {
  it('uses the default fill from the icon list', async () => {
    render(
      <>
        <Icon name="add" data-testid="outlined" />
        <Icon name="cancel" data-testid="filled" />
      </>,
    );

    expect(await screen.findByTestId('outlined')).toHaveStyleRule(
      'font-variation-settings',
      expect.stringContaining("'FILL' 0"),
    );
    expect(await screen.findByTestId('filled')).toHaveStyleRule(
      'font-variation-settings',
      expect.stringContaining("'FILL' 1"),
    );
  });

  it('lets type override the default fill', async () => {
    render(<Icon name="cancel" type="regular" data-testid="icon" />);

    expect(await screen.findByTestId('icon')).toHaveStyleRule(
      'font-variation-settings',
      expect.stringContaining("'FILL' 0"),
    );
  });
});
