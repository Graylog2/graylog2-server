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
import { screen, render } from 'wrappedTestingLibrary';
import Immutable from 'immutable';
import { defaultUser } from 'defaultMockValues';
import userEvent from '@testing-library/user-event';

import { SystemUrlAllowlist } from '@graylog/server-api';

import { adminUser } from 'fixtures/users';
import { asMock } from 'helpers/mocking';
import useCurrentUser from 'hooks/useCurrentUser';

import URLAllowListFormModal from './URLAllowListFormModal';

jest.mock('hooks/useCurrentUser');

jest.mock('@graylog/server-api', () => ({
  SystemUrlAllowlist: { get: jest.fn(), put: jest.fn() },
}));

describe('<URLAllowListFormModal>', () => {
  const renderSUT = () => render(<URLAllowListFormModal newUrlEntry="http://graylog.com" urlType="literal" />);

  beforeEach(() => {
    asMock(useCurrentUser).mockReturnValue(defaultUser);
    asMock(SystemUrlAllowlist.get).mockResolvedValue({ entries: [], disabled: false });
  });

  it('renders elements to add URL to allow list', async () => {
    renderSUT();

    const addButton = await screen.findByRole('button', { name: /add to url allowlist/i });

    expect(addButton).toBeInTheDocument();

    await userEvent.click(addButton);

    expect(await screen.findByText('Allowlist URLs')).toBeInTheDocument();
    expect(screen.getByDisplayValue('http://graylog.com')).toBeInTheDocument();
    expect(screen.getByText(/exact match/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /update configuration/i })).toBeInTheDocument();
    expect(screen.getByText(/cancel/i)).toBeInTheDocument();
  });

  it('does not render if user has no permissions to add to allow list', () => {
    asMock(useCurrentUser).mockReturnValue(adminUser.toBuilder().permissions(Immutable.List([])).build());
    renderSUT();

    expect(screen.queryByRole('button', { name: /add to url allowlist/i })).not.toBeInTheDocument();
  });

  it('does not render if allow list is not loaded', () => {
    asMock(SystemUrlAllowlist.get).mockReturnValue(new Promise(() => {}));

    renderSUT();

    expect(screen.queryByRole('button', { name: /add to url allowlist/i })).not.toBeInTheDocument();
  });

  it('extends existing allow list with given newUrlEntry', async () => {
    asMock(SystemUrlAllowlist.get).mockResolvedValue({
      entries: [{ id: '1234', title: 'localhost', value: 'http://localhost(:\\d+)?', type: 'regex' }],
      disabled: false,
    });

    renderSUT();
    const addButton = await screen.findByRole('button', { name: /add to url allowlist/i });

    expect(addButton).toBeInTheDocument();

    await userEvent.click(addButton);

    expect(await screen.findByText('Allowlist URLs')).toBeInTheDocument();
    expect(screen.getByDisplayValue('http://localhost(:\\d+)?')).toBeInTheDocument();
    expect(screen.getByDisplayValue('http://graylog.com')).toBeInTheDocument();
  });
});
