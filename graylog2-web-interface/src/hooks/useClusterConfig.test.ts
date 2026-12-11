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
import { act, renderHook, waitFor } from 'wrappedTestingLibrary/hooks';

import { SystemClusterConfig } from '@graylog/server-api';

import asMock from 'helpers/mocking/AsMock';
import UserNotification from 'util/UserNotification';

import useClusterConfig, { useUpdateClusterConfig } from './useClusterConfig';

jest.mock('util/UserNotification', () => ({ success: jest.fn(), error: jest.fn() }));
jest.mock('@graylog/server-api', () => ({
  SystemClusterConfig: {
    read: jest.fn(),
    update: jest.fn(),
  },
}));

const configClass = 'org.graylog2.configuration.WelcomePageConfiguration';

describe('useClusterConfig', () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  it('reads the config of a config class', async () => {
    asMock(SystemClusterConfig.read).mockResolvedValue({ disable_metrics: true });

    const { result } = renderHook(() => useClusterConfig(configClass));

    await waitFor(() => expect(result.current.data).toEqual({ disable_metrics: true }));
    expect(SystemClusterConfig.read).toHaveBeenCalledWith(configClass);
  });

  it('notifies and finishes the update only after the config was reloaded', async () => {
    asMock(SystemClusterConfig.read).mockResolvedValueOnce({ disable_metrics: false });
    asMock(SystemClusterConfig.update).mockResolvedValue({ disable_metrics: true });

    const { result } = renderHook(() => ({
      config: useClusterConfig(configClass),
      update: useUpdateClusterConfig(configClass),
    }));

    await waitFor(() => expect(result.current.config.data).toEqual({ disable_metrics: false }));

    let finishReload: (config: { disable_metrics: boolean }) => void;
    asMock(SystemClusterConfig.read).mockReturnValueOnce(
      new Promise((resolve) => {
        finishReload = resolve;
      }),
    );
    let isUpdateDone = false;
    const update = result.current.update.mutateAsync({ disable_metrics: true }).then(() => {
      isUpdateDone = true;
    });

    await waitFor(() => expect(SystemClusterConfig.read).toHaveBeenCalledTimes(2));

    expect(SystemClusterConfig.update).toHaveBeenCalledWith(configClass, { disable_metrics: true });
    expect(UserNotification.success).toHaveBeenCalledWith('Configuration updated successfully');
    expect(isUpdateDone).toBe(false);

    await act(async () => {
      finishReload({ disable_metrics: true });
      await update;
    });

    expect(isUpdateDone).toBe(true);
    await waitFor(() => expect(result.current.config.data).toEqual({ disable_metrics: true }));
  });

  it('notifies when updating the config fails', async () => {
    asMock(SystemClusterConfig.update).mockRejectedValue(new Error('Boom'));

    const { result } = renderHook(() => useUpdateClusterConfig(configClass));

    await expect(result.current.mutateAsync({ disable_metrics: true })).rejects.toThrow('Boom');

    expect(UserNotification.error).toHaveBeenCalledWith(
      'Configuration update failed: Error: Boom',
      `Could not update configuration: ${configClass}`,
    );
  });
});
