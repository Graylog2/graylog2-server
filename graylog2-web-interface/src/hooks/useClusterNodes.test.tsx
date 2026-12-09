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
import { useState } from 'react';
import { renderHook, waitFor } from 'wrappedTestingLibrary/hooks';
import { render, screen, act } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import { SystemCluster } from '@graylog/server-api';

import { asMock } from 'helpers/mocking';
import { clusterNode } from 'fixtures/clusterNodes';

import useClusterNodes, { NODES_REFETCH_INTERVAL } from './useClusterNodes';

jest.mock('@graylog/server-api', () => ({
  SystemCluster: { nodes: jest.fn() },
}));

const node = (nodeId: string, clusterId: string) => clusterNode(nodeId, { cluster_id: clusterId });

const NodeCount = () => {
  const { nodeCount } = useClusterNodes();

  return <span>{nodeCount} nodes</span>;
};

const NodeCounts = () => {
  const [showSecond, setShowSecond] = useState(false);

  return (
    <>
      <NodeCount />
      {showSecond && <NodeCount />}
      <button type="button" onClick={() => setShowSecond(true)}>
        Show second
      </button>
    </>
  );
};

const showSecondCount = () =>
  userEvent
    .setup({ advanceTimers: jest.advanceTimersByTime })
    .click(screen.getByRole('button', { name: 'Show second' }));

describe('useClusterNodes', () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  it('returns the nodes by id, the cluster id and the node count', async () => {
    const nodes = [node('node-1', 'cluster-a'), node('node-2', 'cluster-a')];
    asMock(SystemCluster.nodes).mockResolvedValue({ nodes, total: 2 });

    const { result } = renderHook(() => useClusterNodes());

    await waitFor(() => expect(result.current.nodes).toEqual({ 'node-1': nodes[0], 'node-2': nodes[1] }));

    expect(result.current.clusterId).toBe('CLUSTER-A');
    expect(result.current.nodeCount).toBe(2);
    expect(SystemCluster.nodes).toHaveBeenCalledWith({ requestShouldExtendSession: false });
  });

  it('returns no nodes while loading', () => {
    asMock(SystemCluster.nodes).mockReturnValue(new Promise(() => {}));

    const { result } = renderHook(() => useClusterNodes());

    expect(result.current).toEqual({ nodes: undefined, clusterId: undefined, nodeCount: 0 });
  });

  it('returns an empty list when the cluster has no nodes', async () => {
    asMock(SystemCluster.nodes).mockResolvedValue({ nodes: [], total: 0 });

    const { result } = renderHook(() => useClusterNodes());

    await waitFor(() => expect(result.current.nodes).toEqual({}));

    expect(result.current.clusterId).toBeUndefined();
  });

  it('reloads the nodes periodically when requested', async () => {
    asMock(SystemCluster.nodes).mockResolvedValue({ nodes: [node('node-1', 'cluster-a')], total: 1 });

    renderHook(() => useClusterNodes({ refetchInterval: 10 }));

    await waitFor(() => expect(asMock(SystemCluster.nodes).mock.calls.length).toBeGreaterThan(2));
  });

  describe('when another component mounts', () => {
    beforeEach(() => {
      jest.useFakeTimers();
      asMock(SystemCluster.nodes).mockResolvedValue({ nodes: [node('node-1', 'cluster-a')], total: 1 });
    });

    afterEach(() => {
      jest.useRealTimers();
    });

    it('reuses recently loaded nodes', async () => {
      render(<NodeCounts />);
      await screen.findByText('1 nodes');

      await showSecondCount();

      await waitFor(() => expect(screen.getAllByText('1 nodes')).toHaveLength(2));
      expect(SystemCluster.nodes).toHaveBeenCalledTimes(1);
    });

    it('reloads outdated nodes', async () => {
      render(<NodeCounts />);
      await screen.findByText('1 nodes');

      act(() => {
        jest.advanceTimersByTime(NODES_REFETCH_INTERVAL + 1);
      });

      await showSecondCount();

      await waitFor(() => expect(SystemCluster.nodes).toHaveBeenCalledTimes(2));
    });

    it('does not reload nodes without a mount', async () => {
      render(<NodeCount />);
      await screen.findByText('1 nodes');

      act(() => {
        jest.advanceTimersByTime(NODES_REFETCH_INTERVAL * 3);
      });

      expect(SystemCluster.nodes).toHaveBeenCalledTimes(1);
    });
  });
});
