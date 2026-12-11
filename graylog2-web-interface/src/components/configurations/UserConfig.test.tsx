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

import UserConfig from './UserConfig';

jest.mock('@graylog/server-api', () => ({
  SystemClusterConfig: { read: jest.fn(), update: jest.fn() },
}));
jest.mock('util/UserNotification', () => ({ success: jest.fn(), error: jest.fn() }));

const config = {
  enable_global_session_timeout: true,
  global_session_timeout_interval: 'PT2H',
  restrict_access_token_to_admins: true,
  allow_access_token_for_external_user: false,
  default_ttl_for_new_tokens: 'P7D',
};

describe('UserConfig', () => {
  beforeEach(() => {
    asMock(SystemClusterConfig.read).mockResolvedValue(config);
    asMock(SystemClusterConfig.update).mockImplementation(async (_configClass, newConfig) => newConfig);
  });

  it('shows the configuration and saves it unchanged', async () => {
    render(<UserConfig />);

    await screen.findByText('PT2H');
    await screen.findByText('P7D');
    await userEvent.click(await screen.findByRole('button', { name: /edit configuration/i }));

    expect(
      await screen.findByRole('checkbox', { name: /allow users to create personal access tokens/i }),
    ).not.toBeChecked();

    await userEvent.click(await screen.findByRole('button', { name: /update configuration/i }));

    await waitFor(() =>
      expect(SystemClusterConfig.update).toHaveBeenCalledWith('org.graylog2.users.UserConfiguration', config),
    );
  });

  it('shows an error without edit button when loading fails', async () => {
    asMock(SystemClusterConfig.read).mockRejectedValue(new Error('Boom'));

    render(<UserConfig />);

    await screen.findByText(/Could not load the Users configuration/, undefined, { timeout: 15000 });
    expect(screen.queryByRole('button', { name: /edit configuration/i })).not.toBeInTheDocument();
  }, 20000);
});
