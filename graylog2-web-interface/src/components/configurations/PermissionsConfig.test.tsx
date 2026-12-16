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
import { render, screen, waitFor } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import { SystemClusterConfig } from '@graylog/server-api';

import { asMock } from 'helpers/mocking';

import PermissionsConfig from './PermissionsConfig';

jest.mock('@graylog/server-api', () => ({
  SystemClusterConfig: { read: jest.fn(), update: jest.fn() },
}));
jest.mock('util/UserNotification', () => ({ success: jest.fn(), error: jest.fn() }));

const configClass = 'org.graylog2.users.UserAndTeamsConfig';

describe('PermissionsConfig', () => {
  beforeEach(() => {
    asMock(SystemClusterConfig.read).mockResolvedValue({
      allow_sharing_with_everyone: false,
      allow_sharing_with_users: true,
    });
    asMock(SystemClusterConfig.update).mockImplementation(async (_configClass, config) => config);
  });

  it('shows and saves the configuration', async () => {
    render(<PermissionsConfig />);

    await screen.findByText('Disabled');
    await userEvent.click(await screen.findByRole('button', { name: /edit configuration/i }));
    await userEvent.click(await screen.findByRole('checkbox', { name: /share with everyone/i }));
    await userEvent.click(await screen.findByRole('button', { name: /update configuration/i }));

    await waitFor(() =>
      expect(SystemClusterConfig.update).toHaveBeenCalledWith(configClass, {
        allow_sharing_with_everyone: true,
        allow_sharing_with_users: true,
      }),
    );
  });

  it('shows the defaults when no configuration was saved', async () => {
    asMock(SystemClusterConfig.read).mockResolvedValue(null);

    render(<PermissionsConfig />);

    expect(await screen.findAllByText('Enabled')).toHaveLength(2);
  });

  it('shows an error without edit button when loading fails', async () => {
    asMock(SystemClusterConfig.read).mockRejectedValue(new Error('Boom'));

    render(<PermissionsConfig />);

    await screen.findByText(/Could not load the Permissions configuration/, undefined, { timeout: 15000 });
    expect(screen.queryByRole('button', { name: /edit configuration/i })).not.toBeInTheDocument();
  }, 20000);
});
