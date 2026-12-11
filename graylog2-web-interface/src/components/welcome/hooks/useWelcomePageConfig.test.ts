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
import { renderHook, waitFor } from 'wrappedTestingLibrary/hooks';

import { SystemClusterConfig } from '@graylog/server-api';

import asMock from 'helpers/mocking/AsMock';

import useWelcomePageConfig from './useWelcomePageConfig';

jest.mock('@graylog/server-api', () => ({
  SystemClusterConfig: { read: jest.fn() },
}));

describe('useWelcomePageConfig', () => {
  it('keeps metrics disabled while the config is loading', async () => {
    asMock(SystemClusterConfig.read).mockResolvedValue({ disable_metrics: false });

    const { result } = renderHook(() => useWelcomePageConfig());

    expect(result.current.metricsEnabled).toBe(false);

    await waitFor(() => expect(result.current.metricsEnabled).toBe(true));
  });

  it('disables metrics when configured', async () => {
    asMock(SystemClusterConfig.read).mockResolvedValue({ disable_metrics: true });

    const { result } = renderHook(() => useWelcomePageConfig());

    await waitFor(() => expect(SystemClusterConfig.read).toHaveBeenCalled());
    await waitFor(() => expect(result.current.metricsEnabled).toBe(false));
  });
});
