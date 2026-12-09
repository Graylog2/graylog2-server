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

import { asMock } from 'helpers/mocking';
import { clusterNode } from 'fixtures/clusterNodes';
import useClusterNodes from 'hooks/useClusterNodes';

import NodeName from './NodeName';

jest.mock('hooks/useClusterNodes');

const mockNodes = (nodes: ReturnType<typeof useClusterNodes>['nodes']) =>
  asMock(useClusterNodes).mockReturnValue({ nodes, clusterId: undefined, nodeCount: 0, isError: false });

describe('NodeName', () => {
  it('links to the node', async () => {
    mockNodes({ 'node-1': clusterNode('node-1', { short_node_id: 'abc123' }) });

    render(<NodeName nodeId="node-1" />);

    await screen.findByRole('link', { name: /abc123 \/ node-1.example.org/ });
  });

  it('shows a node missing in the cluster as stopped', async () => {
    mockNodes({});

    render(<NodeName nodeId="node-1" />);

    await screen.findByText('stopped node');
  });

  it('does not show a node as stopped while the nodes are loading', async () => {
    mockNodes(undefined);

    render(<NodeName nodeId="node-1" />);

    await screen.findByText('Loading...');

    expect(screen.queryByText('stopped node')).not.toBeInTheDocument();
  });

  it('shows the node id when the nodes cannot be loaded', async () => {
    asMock(useClusterNodes).mockReturnValue({ nodes: undefined, clusterId: undefined, nodeCount: 0, isError: true });

    render(<NodeName nodeId="node-1" />);

    await screen.findByText('node-1');
  });
});
