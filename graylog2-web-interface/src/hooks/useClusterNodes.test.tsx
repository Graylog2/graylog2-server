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
import { useQueryClient } from '@tanstack/react-query';
import { render, screen, act } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import { SystemCluster } from '@graylog/server-api';

import { asMock } from 'helpers/mocking';
import { clusterNode } from 'fixtures/clusterNodes';

import useClusterNodes, {
  MISSING_NODE_TIMEOUT,
  NODES_REFETCH_INTERVAL,
  useClusterNode,
  useNodeNames,
} from './useClusterNodes';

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

const NodeStatus = ({ nodeId }: { nodeId: string }) => {
  const { node: clusterNodeInfo, isNotFound } = useClusterNode(nodeId);

  if (isNotFound) {
    return <span>Not found</span>;
  }

  return <span>{clusterNodeInfo ? clusterNodeInfo.hostname : 'Waiting for node'}</span>;
};

const NodePageAfterCount = ({ nodeId }: { nodeId: string }) => {
  const [showPage, setShowPage] = useState(false);

  return (
    <>
      <NodeCount />
      {showPage && <NodeStatus nodeId={nodeId} />}
      <button type="button" onClick={() => setShowPage(true)}>
        Open node page
      </button>
    </>
  );
};

const NodeStatusWithReload = ({ nodeId }: { nodeId: string }) => {
  const queryClient = useQueryClient();

  return (
    <>
      <NodeStatus nodeId={nodeId} />
      <button type="button" onClick={() => queryClient.invalidateQueries()}>
        Reload
      </button>
    </>
  );
};

const user = () => userEvent.setup({ advanceTimers: jest.advanceTimersByTime });

const showSecondCount = () =>
  userEvent
    .setup({ advanceTimers: jest.advanceTimersByTime })
    .click(screen.getByRole('button', { name: 'Show second' }));

describe('useClusterNodes', () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  afterEach(() => {
    jest.useRealTimers();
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

    expect(result.current).toEqual({ nodes: undefined, clusterId: undefined, nodeCount: 0, isError: false });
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

  it('stops reloading the nodes once the requested interval is no longer needed', async () => {
    jest.useFakeTimers();
    asMock(SystemCluster.nodes)
      .mockResolvedValueOnce({ nodes: [node('node-1', 'cluster-a')], total: 1 })
      .mockResolvedValue({ nodes: [clusterNode('node-1', { is_leader: true })], total: 1 });

    renderHook(() =>
      useClusterNodes({
        refetchInterval: (nodes) => (Object.values(nodes ?? {}).some(({ is_leader }) => is_leader) ? undefined : 10),
      }),
    );
    await waitFor(() => expect(SystemCluster.nodes).toHaveBeenCalledTimes(1));

    await act(async () => {
      await jest.advanceTimersByTimeAsync(NODES_REFETCH_INTERVAL * 3);
    });

    expect(SystemCluster.nodes).toHaveBeenCalledTimes(2);
  });

  it('returns the same node names when only other node attributes change', async () => {
    asMock(SystemCluster.nodes)
      .mockResolvedValueOnce({ nodes: [node('node-1', 'cluster-a')], total: 1 })
      .mockResolvedValueOnce({ nodes: [clusterNode('node-1', { last_seen: '2026-12-09T09:00:00.000Z' })], total: 1 });

    const { result } = renderHook(() => ({ names: useNodeNames(), queryClient: useQueryClient() }));

    await waitFor(() =>
      expect(result.current.names).toEqual({ 'node-1': { short_node_id: 'node-1', hostname: 'node-1.example.org' } }),
    );
    const { names } = result.current;

    await result.current.queryClient.invalidateQueries();

    await waitFor(() => expect(SystemCluster.nodes).toHaveBeenCalledTimes(2));
    expect(result.current.names).toBe(names);
  });

  it('keeps loading the nodes until they could be loaded', async () => {
    jest.useFakeTimers();
    asMock(SystemCluster.nodes)
      .mockRejectedValueOnce(new Error('Service unavailable'))
      .mockResolvedValue({ nodes: [node('node-1', 'cluster-a')], total: 1 });

    render(<NodeCount />);
    await waitFor(() => expect(SystemCluster.nodes).toHaveBeenCalledTimes(1));

    await act(async () => {
      await jest.advanceTimersByTimeAsync(NODES_REFETCH_INTERVAL);
    });

    await screen.findByText('1 nodes');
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

  it('reports when the nodes cannot be loaded', async () => {
    asMock(SystemCluster.nodes).mockRejectedValue(new Error('Service unavailable'));

    const { result } = renderHook(() => useClusterNodes());

    await waitFor(() => expect(result.current.isError).toBe(true));
  });
});

describe('useClusterNode', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    jest.useFakeTimers();
  });

  afterEach(() => {
    jest.useRealTimers();
  });

  it('reloads recently loaded nodes before deciding that a node does not exist', async () => {
    asMock(SystemCluster.nodes)
      .mockResolvedValueOnce({ nodes: [node('node-1', 'cluster-a')], total: 1 })
      .mockResolvedValue({ nodes: [node('node-1', 'cluster-a'), node('node-2', 'cluster-a')], total: 2 });
    render(<NodePageAfterCount nodeId="node-2" />);
    await screen.findByText('1 nodes');

    await user().click(screen.getByRole('button', { name: 'Open node page' }));

    await screen.findByText('node-2.example.org');

    expect(screen.queryByText('Not found')).not.toBeInTheDocument();
  });

  it('does not report a node as missing when reloading the nodes fails', async () => {
    asMock(SystemCluster.nodes)
      .mockResolvedValueOnce({ nodes: [node('node-1', 'cluster-a')], total: 1 })
      .mockRejectedValue(Object.assign(new Error('Bad Gateway'), { status: 502 }));
    render(<NodePageAfterCount nodeId="node-2" />);
    await screen.findByText('1 nodes');

    await user().click(screen.getByRole('button', { name: 'Open node page' }));
    await act(async () => {
      await jest.advanceTimersByTimeAsync(MISSING_NODE_TIMEOUT);
    });

    expect(screen.getByText('Waiting for node')).toBeInTheDocument();
    expect(screen.queryByText('Not found')).not.toBeInTheDocument();
  });

  it('does not report a node as missing without a node id', async () => {
    asMock(SystemCluster.nodes).mockResolvedValue({ nodes: [node('node-1', 'cluster-a')], total: 1 });

    const { result } = renderHook(() => useClusterNode(undefined));

    await waitFor(() => expect(SystemCluster.nodes).toHaveBeenCalled());

    expect(result.current).toEqual({ node: undefined, isNotFound: false });
  });

  it('keeps reloading the nodes while the node is missing', async () => {
    asMock(SystemCluster.nodes)
      .mockResolvedValueOnce({ nodes: [node('node-1', 'cluster-a')], total: 1 })
      .mockResolvedValue({ nodes: [node('node-1', 'cluster-a'), node('node-2', 'cluster-a')], total: 2 });
    render(<NodeStatus nodeId="node-2" />);
    await screen.findByText('Not found');

    await act(async () => {
      await jest.advanceTimersByTimeAsync(NODES_REFETCH_INTERVAL);
    });

    await screen.findByText('node-2.example.org');
  });

  it('keeps waiting instead of reporting a node as missing when it disappears after it was found', async () => {
    asMock(SystemCluster.nodes)
      .mockResolvedValueOnce({ nodes: [node('node-1', 'cluster-a')], total: 1 })
      .mockResolvedValue({ nodes: [], total: 0 });
    render(<NodeStatusWithReload nodeId="node-1" />);
    await screen.findByText('node-1.example.org');

    await user().click(screen.getByRole('button', { name: 'Reload' }));

    await screen.findByText('Waiting for node');

    expect(screen.queryByText('Not found')).not.toBeInTheDocument();
  });

  it('reports a node which was found as missing once it has been gone for a while', async () => {
    asMock(SystemCluster.nodes)
      .mockResolvedValueOnce({ nodes: [node('node-1', 'cluster-a')], total: 1 })
      .mockResolvedValue({ nodes: [], total: 0 });
    render(<NodeStatusWithReload nodeId="node-1" />);
    await screen.findByText('node-1.example.org');

    await user().click(screen.getByRole('button', { name: 'Reload' }));
    await screen.findByText('Waiting for node');

    await act(async () => {
      await jest.advanceTimersByTimeAsync(MISSING_NODE_TIMEOUT);
    });

    await screen.findByText('Not found');
  });
});
