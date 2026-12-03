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

import { asMock, MockStore } from 'helpers/mocking';
import AppConfig from 'util/AppConfig';

import LinkToNode from './LinkToNode';

jest.mock('util/AppConfig');

jest.mock('stores/nodes/NodesStore', () => ({
  NodesStore: MockStore([
    'getInitialState',
    () => ({ nodes: { 'graylog-node-1': { short_node_id: 'graylog-', hostname: 'graylog-0' } } }),
  ]),
}));

describe('LinkToNode with a text', () => {
  beforeEach(() => {
    asMock(AppConfig.isCloud).mockReturnValue(false);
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
