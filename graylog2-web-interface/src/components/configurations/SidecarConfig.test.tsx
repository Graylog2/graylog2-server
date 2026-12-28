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

import asMock from 'helpers/mocking/AsMock';

import SidecarConfig from './SidecarConfig';

const mockConfig = {
  sidecar_configuration_override: false,
  sidecar_expiration_threshold: 'P14D',
  sidecar_inactive_threshold: 'PT1M',
  sidecar_send_status: true,
  sidecar_update_interval: 'PT30S',
};

jest.mock('util/UserNotification', () => ({ success: jest.fn(), error: jest.fn() }));
jest.mock('@graylog/server-api', () => ({
  SystemClusterConfig: {
    read: jest.fn(),
    update: jest.fn(),
  },
}));

describe('SidecarConfig', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    asMock(SystemClusterConfig.read).mockResolvedValue(mockConfig);
    asMock(SystemClusterConfig.update).mockImplementation(async (_key, config) => config);
  });

  it('updates config after change', async () => {
    render(<SidecarConfig />);

    const editButton = await screen.findByRole('button', { name: /edit configuration/i });

    await userEvent.click(editButton);

    await userEvent.click(
      await screen.findByRole('checkbox', {
        name: /override sidecar configuration/i,
      }),
    );

    await userEvent.click(
      await screen.findByRole('button', {
        name: /update configuration/i,
      }),
    );

    await waitFor(() => {
      expect(SystemClusterConfig.update).toHaveBeenCalledWith(
        'org.graylog.plugins.sidecar.system.SidecarConfiguration',
        expect.objectContaining({ sidecar_configuration_override: true }),
      );
    });
  });

  it('shows the defaults when no config was saved yet', async () => {
    asMock(SystemClusterConfig.read).mockResolvedValue(null);

    render(<SidecarConfig />);

    await screen.findByText('PT1M');
    await screen.findByRole('button', { name: /edit configuration/i });
  });

  it('shows an error instead of the config when loading it fails', async () => {
    asMock(SystemClusterConfig.read).mockRejectedValue(new Error('Boom'));

    render(<SidecarConfig />);

    await screen.findByText(/Could not load the Sidecars configuration. Boom/);

    expect(screen.queryByRole('button', { name: /edit configuration/i })).not.toBeInTheDocument();
  });
});
