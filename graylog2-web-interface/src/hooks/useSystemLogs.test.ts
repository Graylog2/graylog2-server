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

import { asMock } from 'helpers/mocking';
import { fetchSystemLogs } from 'hooks/useClusterOverview';

import useSystemLogs from './useSystemLogs';

jest.mock('hooks/useClusterOverview', () => ({ fetchSystemLogs: jest.fn() }));

describe('useSystemLogs', () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  it('returns the logs of the node', async () => {
    asMock(fetchSystemLogs).mockResolvedValue('First log line');

    const { result } = renderHook(() => useSystemLogs('node-1', 100));

    await waitFor(() => expect(result.current.logs).toBe('First log line'));

    expect(result.current.takenAt).toBeInstanceOf(Date);
    expect(fetchSystemLogs).toHaveBeenCalledWith('node-1', 100);
  });

  it('does not retry failed requests', async () => {
    asMock(fetchSystemLogs).mockRejectedValue(new Error('Boom'));

    const { result } = renderHook(() => useSystemLogs('node-1', 100), {
      queryClientOptions: { defaultOptions: { queries: { retry: 3, retryDelay: 0 } } },
    });

    await waitFor(() => expect(result.current.isFetching).toBe(false));

    expect(fetchSystemLogs).toHaveBeenCalledTimes(1);
  });
});
