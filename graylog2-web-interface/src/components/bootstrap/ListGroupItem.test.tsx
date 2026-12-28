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
import { render, screen, within } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import ListGroup from './ListGroup';
import ListGroupItem from './ListGroupItem';

describe('ListGroupItem', () => {
  it('shows actions next to the item, not inside its button', async () => {
    const onClick = jest.fn();
    const onDelete = jest.fn();
    render(
      <ListGroup>
        <ListGroupItem
          onClick={onClick}
          actions={
            <button type="button" onClick={onDelete}>
              Delete
            </button>
          }>
          First chat
        </ListGroupItem>
      </ListGroup>,
    );

    const item = await screen.findByRole('button', { name: 'First chat' });

    expect(within(item).queryByRole('button', { name: 'Delete' })).not.toBeInTheDocument();

    // The actions only take pointer events while the item is hovered, which jsdom does not apply; keyboard users
    // reach them by tabbing from the item.
    await userEvent.tab();
    await userEvent.tab();

    expect(screen.getByRole('button', { name: 'Delete' })).toHaveFocus();

    await userEvent.keyboard('{Enter}');

    expect(onDelete).toHaveBeenCalled();
    expect(onClick).not.toHaveBeenCalled();
  });

  it('announces the active item as the current one', async () => {
    render(
      <ListGroup>
        <ListGroupItem active onClick={jest.fn()}>
          Current chat
        </ListGroupItem>
        <ListGroupItem onClick={jest.fn()}>Other chat</ListGroupItem>
      </ListGroup>,
    );

    expect(await screen.findByRole('button', { name: 'Current chat' })).toHaveAttribute('aria-current', 'true');
    expect(screen.getByRole('button', { name: 'Other chat' })).not.toHaveAttribute('aria-current');
  });
});
