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

import { SystemClusterConfig, SystemUrlAllowlist } from '@graylog/server-api';

import { asMock } from 'helpers/mocking';
import type { AllowListConfig } from 'components/configurations/Types';

import UrlAllowListConfig from './UrlAllowListConfig';

const mockConfig: AllowListConfig = {
  entries: [
    {
      id: 'f7033f1f-d50f-4323-96df-294ede41d951',
      value: 'http://localhost:8080/system1/',
      title: 'Test Item 1',
      type: 'regex',
    },
    {
      id: '636a2d40-c4c5-40b9-ab3a-48cf7978e9af',
      value: 'http://localhost:8080/system2/',
      title: 'Test Item 2',
      type: 'regex',
    },
    {
      id: 'f28fd891-5f2d-4128-9a94-e97c1ab07a1f',
      value: 'http://localhost:8080/system3/',
      title: 'Test Item 3',
      type: 'literal',
    },
  ],
  disabled: false,
};

jest.mock('@graylog/server-api', () => ({
  SystemClusterConfig: { read: jest.fn() },
  SystemUrlAllowlist: { get: jest.fn(), put: jest.fn() },
  ToolsRegexTester: { validateRegex: jest.fn(() => Promise.resolve({ is_valid: true })) },
}));
jest.mock('util/UserNotification', () => ({ success: jest.fn(), error: jest.fn() }));

describe('UrlAllowListConfig', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    asMock(SystemClusterConfig.read).mockResolvedValue(mockConfig);
    asMock(SystemUrlAllowlist.put).mockResolvedValue(undefined);
  });

  describe('render the UrlAllowListConfig component', () => {
    it('should display Url list table', async () => {
      render(<UrlAllowListConfig />);
      await screen.findByText('Test Item 1');
      await screen.findByText('Test Item 2');
      await screen.findByText('Test Item 3');
    });
  });

  it('shows an error when the allowlist cannot be loaded', async () => {
    asMock(SystemClusterConfig.read).mockRejectedValue(new Error('Boom'));

    render(<UrlAllowListConfig />);

    await screen.findByText(/Could not load the URL Allowlist configuration/, undefined, { timeout: 15000 });
    expect(screen.queryByRole('button', { name: /edit configuration/i })).not.toBeInTheDocument();
  }, 20000);

  it('saves the allowlist', async () => {
    render(<UrlAllowListConfig />);

    await userEvent.click(await screen.findByRole('button', { name: /edit configuration/i }));
    await userEvent.click(await screen.findByRole('button', { name: /update configuration/i }));

    expect(SystemUrlAllowlist.put).toHaveBeenCalledWith(mockConfig);
    await waitFor(() => expect(SystemClusterConfig.read).toHaveBeenCalledTimes(2));
    expect(SystemUrlAllowlist.get).not.toHaveBeenCalled();
  });

  it('saves the title as typed', async () => {
    render(<UrlAllowListConfig />);

    await userEvent.click(await screen.findByRole('button', { name: /edit configuration/i }));
    await userEvent.type(await screen.findByDisplayValue('Test Item 1'), ' renamed');
    const submitButton = await screen.findByRole('button', { name: /update configuration/i });
    await waitFor(() => expect(submitButton).toBeEnabled());
    await userEvent.click(submitButton);

    expect(SystemUrlAllowlist.put).toHaveBeenCalledWith({
      ...mockConfig,
      entries: [{ ...mockConfig.entries[0], title: 'Test Item 1 renamed' }, ...mockConfig.entries.slice(1)],
    });
  });

  it('shows the backend default when no allowlist was saved', async () => {
    asMock(SystemClusterConfig.read).mockResolvedValue(null);

    render(<UrlAllowListConfig />);

    await screen.findByText('(Disabled)');
  });
});
