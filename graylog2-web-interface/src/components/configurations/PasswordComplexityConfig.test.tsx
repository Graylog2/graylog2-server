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
import { render, screen, waitFor } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import { SystemClusterConfig } from '@graylog/server-api';

import asMock from 'helpers/mocking/AsMock';
import useSendTelemetry from 'logic/telemetry/useSendTelemetry';

import PasswordComplexityConfig from './PasswordComplexityConfig';

const mockConfig = {
  min_length: 8,
  require_uppercase: false,
  require_lowercase: true,
  require_numbers: true,
  require_special_chars: false,
};

jest.mock('logic/telemetry/useSendTelemetry');
jest.mock('util/UserNotification', () => ({ success: jest.fn(), error: jest.fn() }));
jest.mock('@graylog/server-api', () => ({
  SystemClusterConfig: {
    read: jest.fn(),
    update: jest.fn(),
  },
}));

describe('PasswordComplexityConfig', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    asMock(useSendTelemetry).mockReturnValue(jest.fn());
    asMock(SystemClusterConfig.read).mockResolvedValue(mockConfig);
    asMock(SystemClusterConfig.update).mockImplementation(async (_key, config) => config);
  });

  it('renders current password requirements', async () => {
    render(<PasswordComplexityConfig />);

    expect(await screen.findByRole('definition', { name: /require lowercase letters:/i })).toHaveTextContent(
      /Required/i,
    );
  });

  it('shows an error and no edit button when loading the configuration fails', async () => {
    asMock(SystemClusterConfig.read).mockRejectedValue(new Error('Boom'));

    render(<PasswordComplexityConfig />);

    await screen.findByText(/Could not load the Password Complexity configuration. Boom/);

    expect(screen.queryByRole('button', { name: /edit configuration/i })).not.toBeInTheDocument();
  });

  it('shows the defaults when no configuration was saved', async () => {
    asMock(SystemClusterConfig.read).mockResolvedValue(null);

    render(<PasswordComplexityConfig />);

    await screen.findByRole('button', { name: /edit configuration/i });
  });

  it('saves updated configuration', async () => {
    render(<PasswordComplexityConfig />);

    const editButton = await screen.findByRole('button', { name: /edit configuration/i });

    await userEvent.click(editButton);

    const minLengthInput = await screen.findByLabelText(/minimum length/i, { selector: 'input' });

    await userEvent.clear(minLengthInput);
    await userEvent.type(minLengthInput, '12');
    await userEvent.click(await screen.findByLabelText(/require uppercase letters/i, { selector: 'input' }));
    await userEvent.click(await screen.findByLabelText(/require special characters/i, { selector: 'input' }));

    await userEvent.click(await screen.findByRole('button', { name: /update configuration/i }));

    await waitFor(() => {
      expect(SystemClusterConfig.update).toHaveBeenCalledWith('org.graylog2.users.PasswordComplexityConfig', {
        min_length: 12,
        require_uppercase: true,
        require_lowercase: true,
        require_numbers: true,
        require_special_chars: true,
      });
    });
  });
});
