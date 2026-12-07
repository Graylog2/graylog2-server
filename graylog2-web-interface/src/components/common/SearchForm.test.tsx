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
import userEvent from '@testing-library/user-event';

import SearchForm from './SearchForm';

describe('SearchForm', () => {
  it('names its input for screen readers when it has no visible label', async () => {
    render(<SearchForm ariaLabel="Search chats" placeholder="Search chats" />);

    await screen.findByRole('textbox', { name: 'Search chats' });
  });

  it('uses the given id for its input and label, so two forms on a page do not clash', async () => {
    render(
      <>
        <SearchForm id="first-search" label="First" />
        <SearchForm id="second-search" label="Second" />
      </>,
    );

    expect(await screen.findByRole('textbox', { name: 'First' })).toHaveAttribute('id', 'first-search');
    expect(screen.getByRole('textbox', { name: 'Second' })).toHaveAttribute('id', 'second-search');
  });

  it('shows a new query its parent passes', async () => {
    const { rerender } = render(<SearchForm ariaLabel="Search" query="first" />);

    expect(await screen.findByRole('textbox', { name: 'Search' })).toHaveValue('first');

    rerender(<SearchForm ariaLabel="Search" query="second" />);

    expect(screen.getByRole('textbox', { name: 'Search' })).toHaveValue('second');
  });

  it('reports what the user types', async () => {
    const onQueryChange = jest.fn();
    render(<SearchForm ariaLabel="Search" fullWidth onQueryChange={onQueryChange} />);

    await userEvent.type(await screen.findByRole('textbox', { name: 'Search' }), 'logs');

    expect(onQueryChange).toHaveBeenLastCalledWith('logs');
  });
});
