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

import { SystemClusterConfig } from '@graylog/server-api';

import asMock from 'helpers/mocking/AsMock';
import mockSearchClusterConfig from 'fixtures/searchClusterConfig';
import useSendTelemetry from 'logic/telemetry/useSendTelemetry';
import useMinimumRefreshInterval from 'views/hooks/useMinimumRefreshInterval';

import SearchesConfig from './SearchesConfig';

jest.mock('logic/telemetry/useSendTelemetry');
jest.mock('views/hooks/useMinimumRefreshInterval');
jest.mock('util/UserNotification', () => ({ success: jest.fn(), error: jest.fn() }));
jest.mock('@graylog/server-api', () => ({
  SystemClusterConfig: {
    read: jest.fn(),
    update: jest.fn(),
  },
}));

describe('SearchesConfig', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    asMock(useSendTelemetry).mockReturnValue(jest.fn());
    asMock(useMinimumRefreshInterval).mockReturnValue({ data: 'PT1S', isInitialLoading: false });
  });

  it('shows the saved time range presets without opening the edit modal', async () => {
    asMock(SystemClusterConfig.read).mockResolvedValue({
      ...mockSearchClusterConfig,
      quick_access_timerange_presets: [
        { id: 'preset-1', timerange: { type: 'relative', from: 900 }, description: 'Saved preset' },
      ],
    });

    render(<SearchesConfig />);

    await screen.findByText('Saved preset');
  });

  it('shows an error and no edit button when loading the configuration fails', async () => {
    asMock(SystemClusterConfig.read).mockRejectedValue(new Error('Boom'));

    render(<SearchesConfig />);

    await screen.findByText(/Could not load the Search configuration. Boom/);

    expect(screen.queryByRole('button', { name: /edit configuration/i })).not.toBeInTheDocument();
  });
});
