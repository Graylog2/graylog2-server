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
import usePluginEntities from 'hooks/usePluginEntities';
import FetchError from 'logic/errors/FetchError';
import UserNotification from 'util/UserNotification';
import type { SystemConfigurationComponentProps } from 'views/types';

import PluginsConfig from './PluginsConfig';

jest.mock('hooks/usePluginEntities');
jest.mock('util/UserNotification', () => ({ success: jest.fn(), error: jest.fn() }));
jest.mock('@graylog/server-api', () => ({
  SystemClusterConfig: {
    read: jest.fn(),
    update: jest.fn(),
  },
}));

type PluginConfig = { enabled: boolean };

const PluginConfigComponent = ({ config, updateConfig }: SystemConfigurationComponentProps<PluginConfig>) => (
  <div>
    <span>Plugin enabled: {String(config?.enabled)}</span>
    <button type="button" onClick={() => updateConfig({ enabled: !config?.enabled }).catch(() => {})}>
      Toggle plugin
    </button>
  </div>
);

describe('PluginsConfig', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    asMock(usePluginEntities).mockReturnValue([
      { configType: 'org.example.PluginConfig', displayName: 'Example Plugin', component: PluginConfigComponent },
      { configType: 'org.example.LocalConfig', skipClusterConfigRequest: true, component: () => null },
    ]);
    asMock(SystemClusterConfig.read).mockResolvedValue({ enabled: false });
    asMock(SystemClusterConfig.update).mockImplementation(async (_configType, config) => config);
  });

  it('passes the loaded config to the plugin component and saves updates', async () => {
    render(<PluginsConfig />);

    await screen.findByText('Plugin enabled: false');

    expect(SystemClusterConfig.read).toHaveBeenCalledWith('org.example.PluginConfig');
    expect(SystemClusterConfig.read).not.toHaveBeenCalledWith('org.example.LocalConfig');

    asMock(SystemClusterConfig.read).mockResolvedValue({ enabled: true });
    await userEvent.click(await screen.findByRole('button', { name: /toggle plugin/i }));

    await waitFor(() =>
      expect(SystemClusterConfig.update).toHaveBeenCalledWith('org.example.PluginConfig', { enabled: true }),
    );
    await screen.findByText('Plugin enabled: true');
  });

  it('shows an error next to the plugin section when its config failed to load', async () => {
    asMock(SystemClusterConfig.read).mockRejectedValue(new FetchError('Not Found', 404, 'Boom'));

    render(<PluginsConfig />);

    await screen.findByText(/Could not load configuration. .*Boom/);

    expect(screen.getByText('Plugin enabled: undefined')).toBeInTheDocument();
  });

  it('does not save defaults over a config which failed to load', async () => {
    asMock(SystemClusterConfig.read).mockRejectedValue(new FetchError('Not Found', 404, 'Boom'));

    render(<PluginsConfig />);

    await userEvent.click(await screen.findByRole('button', { name: /toggle plugin/i }));

    await waitFor(() =>
      expect(UserNotification.error).toHaveBeenCalledWith(
        'The configuration could not be loaded, so it was not saved to avoid overwriting it.',
        'Could not update configuration: org.example.PluginConfig',
      ),
    );
    expect(SystemClusterConfig.update).not.toHaveBeenCalled();
  });
});
