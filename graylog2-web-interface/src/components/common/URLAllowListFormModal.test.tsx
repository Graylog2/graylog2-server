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
jest.mock('util/UserNotification', () => ({ success: jest.fn(), error: jest.fn() }));

describe('<URLAllowListFormModal>', () => {
  const renderSUT = () => render(<URLAllowListFormModal newUrlEntry="http://graylog.com" urlType="literal" />);

  beforeEach(() => {
    jest.clearAllMocks();
    asMock(useCurrentUser).mockReturnValue(defaultUser);
    asMock(SystemUrlAllowlist.get).mockResolvedValue({ entries: [], disabled: false });
  });

  it('renders elements to add URL to allow list', async () => {
    renderSUT();

    await userEvent.click(await screen.findByRole('button', { name: /add to url allowlist/i }));

    await screen.findByText('Allowlist URLs');
    expect(screen.getByDisplayValue('http://graylog.com')).toBeInTheDocument();
    expect(screen.getByText(/exact match/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /update configuration/i })).toBeInTheDocument();
    expect(screen.getByText(/cancel/i)).toBeInTheDocument();
  });

  it('does not load or render the allow list without permissions', () => {
    asMock(useCurrentUser).mockReturnValue(adminUser.toBuilder().permissions(Immutable.List([])).build());
    renderSUT();

    expect(SystemUrlAllowlist.get).not.toHaveBeenCalled();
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
    await userEvent.click(await screen.findByRole('button', { name: /add to url allowlist/i }));

    await screen.findByText('Allowlist URLs');
    expect(screen.getByDisplayValue('http://localhost(:\\d+)?')).toBeInTheDocument();
    expect(screen.getByDisplayValue('http://graylog.com')).toBeInTheDocument();
  });

  it('uses the latest suggested URL while the modal is open', async () => {
    const { rerender } = renderSUT();
    await userEvent.click(await screen.findByRole('button', { name: /add to url allowlist/i }));
    await screen.findByDisplayValue('http://graylog.com');

    rerender(<URLAllowListFormModal newUrlEntry="http://graylog.org" urlType="literal" />);

    await screen.findByDisplayValue('http://graylog.org');
    expect(screen.queryByDisplayValue('http://graylog.com')).not.toBeInTheDocument();
  });

  it('starts from the saved allow list when opened again after saving', async () => {
    asMock(SystemUrlAllowlist.put).mockResolvedValue(undefined);

    renderSUT();
    await userEvent.click(await screen.findByRole('button', { name: /add to url allowlist/i }));
    await screen.findByText('Allowlist URLs');
    await userEvent.type(screen.getAllByRole('textbox')[0], 'Example');
    const submitButton = await screen.findByRole('button', { name: /update configuration/i });
    await waitFor(() => expect(submitButton).toBeEnabled());
    await userEvent.click(submitButton);

    await waitFor(() => expect(SystemUrlAllowlist.put).toHaveBeenCalled());
    await waitFor(() => expect(screen.queryByText('Allowlist URLs')).not.toBeInTheDocument());

    await userEvent.click(await screen.findByRole('button', { name: /add to url allowlist/i }));

    await screen.findByText('Allowlist URLs');
    expect(screen.getAllByDisplayValue('http://graylog.com')).toHaveLength(2);
  });
});
