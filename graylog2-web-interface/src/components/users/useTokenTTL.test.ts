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
import { renderHook, act } from 'wrappedTestingLibrary/hooks';
import { waitFor } from 'wrappedTestingLibrary';

import { SystemClusterConfig } from '@graylog/server-api';

import { asMock } from 'helpers/mocking';

import useTokenTTL from './useTokenTTL';

jest.mock('@graylog/server-api', () => ({
  SystemClusterConfig: { read: jest.fn() },
}));

describe('useTokenTTL', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    asMock(SystemClusterConfig.read).mockResolvedValue({ default_ttl_for_new_tokens: 'P7D' });
  });

  it('uses the configured default TTL and resets to it', async () => {
    const { result } = renderHook(() => useTokenTTL());

    await waitFor(() => expect(result.current.tokenTtl).toBe('P7D'));

    act(() => result.current.setTokenTtl('P1D'));

    expect(result.current.tokenTtl).toBe('P1D');

    act(() => result.current.resetTokenTtl());

    expect(result.current.tokenTtl).toBe('P7D');
  });

  it('uses a forced default without loading the configuration', () => {
    const { result } = renderHook(() => useTokenTTL('PT12H'));

    expect(result.current.tokenTtl).toBe('PT12H');
    expect(SystemClusterConfig.read).not.toHaveBeenCalled();
  });
});
