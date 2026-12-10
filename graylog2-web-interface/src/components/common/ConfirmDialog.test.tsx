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

import ConfirmDialog from './ConfirmDialog';

describe('ConfirmDialog', () => {
  it('confirms a destructive action with its danger button', async () => {
    const onConfirm = jest.fn();
    render(
      <ConfirmDialog show title="Delete chat?" btnConfirmText="Delete" btnConfirmStyle="danger" onConfirm={onConfirm}>
        This action cannot be undone.
      </ConfirmDialog>,
    );

    await userEvent.click(await screen.findByRole('button', { name: 'Delete' }));

    expect(onConfirm).toHaveBeenCalled();
  });

  it('lets the user cancel', async () => {
    const onCancel = jest.fn();
    render(
      <ConfirmDialog show title="Delete chat?" onConfirm={jest.fn()} onCancel={onCancel}>
        This action cannot be undone.
      </ConfirmDialog>,
    );

    await userEvent.click(await screen.findByRole('button', { name: 'Cancel' }));

    expect(onCancel).toHaveBeenCalled();
  });
});
