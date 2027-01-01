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
import { renderHook } from 'wrappedTestingLibrary/hooks';
import { waitFor } from 'wrappedTestingLibrary';

import { ClusterDrain } from '@graylog/server-api';

import { asMock } from 'helpers/mocking';
import usePermissions from 'hooks/usePermissions';

import useNodeDrainStatus from './useNodeDrainStatus';

jest.mock('@graylog/server-api', () => ({
  ClusterDrain: {
    status: jest.fn(),
  },
}));

jest.mock('hooks/usePermissions');

const NODE_ID = 'a853111d-85ce-42c0-bc6d-22f7f0fecbb4';

const permitDraining = (permitted: boolean) =>
  asMock(usePermissions).mockReturnValue({
    isPermitted: (permission) => permitted && permission === 'node:drain',
    isAnyPermitted: () => permitted,
    isAdmin: false,
  });

describe('useNodeDrainStatus', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    permitDraining(true);
    asMock(ClusterDrain.status).mockResolvedValue({
      lifecycle: 'DRAINING',
      load_balancer_status: 'DEAD',
      draining: true,
      drained: false,
      is_processing: true,
      inputs_stopped: true,
      running_inputs: 2,
      pending_work: [
        { type: 'JOURNAL', name: 'Message processing', pending: 1234 },
        { type: 'JOBS', name: 'Job scheduler', pending: 0 },
      ],
    });
  });

  it('returns what the node still has to finish, without extending the session', async () => {
    const { result } = renderHook(() => useNodeDrainStatus(NODE_ID, { enabled: true }));

    await waitFor(() =>
      expect(result.current.drainStatus).toEqual({
        drained: false,
        pendingWork: [
          { name: 'Running inputs', pending: 2 },
          { name: 'Message processing', pending: 1234 },
        ],
      }),
    );
    expect(ClusterDrain.status).toHaveBeenCalledWith(NODE_ID, { requestShouldExtendSession: false });
  });

  it('does not fetch the status of a node that is not draining', () => {
    const { result } = renderHook(() => useNodeDrainStatus(NODE_ID, { enabled: false }));

    expect(result.current.drainStatus).toBeUndefined();
    expect(ClusterDrain.status).not.toHaveBeenCalled();
  });

  it('does not fetch the status without the permission to drain nodes', () => {
    permitDraining(false);

    const { result } = renderHook(() => useNodeDrainStatus(NODE_ID, { enabled: true }));

    expect(result.current.drainStatus).toBeUndefined();
    expect(ClusterDrain.status).not.toHaveBeenCalled();
  });
});
