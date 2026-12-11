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

import McpConfig from './McpConfig';

jest.mock('util/UserNotification', () => ({ success: jest.fn(), error: jest.fn() }));
jest.mock('@graylog/server-api', () => ({
  SystemClusterConfig: {
    read: jest.fn(),
    update: jest.fn(),
  },
}));

describe('McpConfig', () => {
  it('shows an error and no edit button when loading the configuration fails', async () => {
    asMock(SystemClusterConfig.read).mockRejectedValue(new Error('Boom'));

    render(<McpConfig />);

    await screen.findByText(/Could not load the MCP configuration. Boom/);

    expect(screen.queryByRole('button', { name: /edit configuration/i })).not.toBeInTheDocument();
  });
});
