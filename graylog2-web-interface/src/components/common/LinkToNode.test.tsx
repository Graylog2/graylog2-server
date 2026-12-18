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
import AppConfig from 'util/AppConfig';
import { clusterNode } from 'fixtures/clusterNodes';
import useClusterNodes from 'hooks/useClusterNodes';

import LinkToNode from './LinkToNode';

jest.mock('hooks/useClusterNodes');
jest.mock('util/AppConfig');

const mockNodes = (nodes: ReturnType<typeof useClusterNodes>['nodes'], isError = false) =>
  asMock(useClusterNodes).mockReturnValue({ nodes, clusterId: undefined, nodeCount: 0, isError });

describe('LinkToNode', () => {
  beforeEach(() => {
    asMock(AppConfig.isCloud).mockReturnValue(false);
  });

  it('links to the node', async () => {
    mockNodes({ 'node-1': clusterNode('node-1', { short_node_id: 'abc123' }) });

    render(<LinkToNode nodeId="node-1" />);

    await screen.findByRole('link', { name: /abc123/ });
  });

  it('shows a node missing in the cluster as unknown', async () => {
    mockNodes({});

    render(<LinkToNode nodeId="node-1" />);

    await screen.findByText('Unknown Node');
  });

  it('shows a spinner while the nodes are loading', async () => {
    mockNodes(undefined);

    render(<LinkToNode nodeId="node-1" />);

    await screen.findByText('Loading...');
  });

  it('shows the node id when the nodes cannot be loaded', async () => {
    mockNodes(undefined, true);

    render(<LinkToNode nodeId="node-1" />);

    await screen.findByText('node-1');
  });
});

describe('LinkToNode with a text', () => {
  beforeEach(() => {
    asMock(AppConfig.isCloud).mockReturnValue(false);
    mockNodes({ 'graylog-node-1': clusterNode('graylog-node-1', { short_node_id: 'graylog-', hostname: 'graylog-0' }) });
  });

  it("links a node of the cluster to the node's page", async () => {
    render(<LinkToNode nodeId="graylog-node-1">the first node</LinkToNode>);

    expect(await screen.findByRole('link', { name: 'the first node' })).toHaveAttribute(
      'href',
      expect.stringContaining('graylog-node-1'),
    );
  });

  it('shows the text for an id that is no node of the cluster', async () => {
    render(<LinkToNode nodeId="0b9d6f4e">the first node</LinkToNode>);

    await screen.findByText('the first node');

    expect(screen.queryByRole('link')).not.toBeInTheDocument();
  });

  it('shows the text in Graylog Cloud', async () => {
    asMock(AppConfig.isCloud).mockReturnValue(true);
    render(<LinkToNode nodeId="graylog-node-1">the first node</LinkToNode>);

    await screen.findByText('the first node');

    expect(screen.queryByRole('link')).not.toBeInTheDocument();
  });
});
