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
import { render, waitFor } from 'wrappedTestingLibrary';

import { asMock } from 'helpers/mocking';
import useClusterNodes from 'hooks/useClusterNodes';

import NodeOrGlobalSelect from './NodeOrGlobalSelect';

jest.mock('hooks/useClusterNodes');

const node = (nodeId: string) => ({
  node_id: nodeId,
  short_node_id: nodeId,
  cluster_id: 'cluster-a',
  hostname: `${nodeId}.example.org`,
  is_leader: false,
  is_master: false,
  last_seen: '2026-12-09T08:00:00.000Z',
  transport_address: `http://${nodeId}.example.org:9000/api/`,
});

describe('NodeOrGlobalSelect', () => {
  it('selects the only node of the cluster', async () => {
    asMock(useClusterNodes).mockReturnValue({
      nodes: { 'node-1': node('node-1') },
      clusterId: 'CLUSTER-A',
      nodeCount: 1,
    });
    const onChange = jest.fn();

    render(<NodeOrGlobalSelect onChange={onChange} />);

    await waitFor(() => expect(onChange).toHaveBeenCalledWith('node', 'node-1'));
  });

  it('does not select a node when the cluster has several nodes', () => {
    asMock(useClusterNodes).mockReturnValue({
      nodes: { 'node-1': node('node-1'), 'node-2': node('node-2') },
      clusterId: 'CLUSTER-A',
      nodeCount: 2,
    });
    const onChange = jest.fn();

    render(<NodeOrGlobalSelect onChange={onChange} />);

    expect(onChange).not.toHaveBeenCalled();
  });

  it('keeps a selected node', () => {
    asMock(useClusterNodes).mockReturnValue({
      nodes: { 'node-1': node('node-1') },
      clusterId: 'CLUSTER-A',
      nodeCount: 1,
    });
    const onChange = jest.fn();

    render(<NodeOrGlobalSelect onChange={onChange} node="node-1" />);

    expect(onChange).not.toHaveBeenCalled();
  });
});
