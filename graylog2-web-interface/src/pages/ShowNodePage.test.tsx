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
import { useClusterNode } from 'hooks/useClusterNodes';
import { fetchNodeJvm } from 'hooks/useClusterOverview';
import type { SystemOverview } from 'stores/cluster/types';
import { fetchInputStates } from 'hooks/useInputsStates';
import useInputTypesDescriptions from 'hooks/useInputTypesDescriptions';
import usePluginList from 'hooks/usePluginList';

import ShowNodePage from './ShowNodePage';

jest.mock('routing/useParams', () => () => ({ nodeId: 'unknown-node' }));
jest.mock('hooks/useClusterNodes');
const mockClusterOverview = jest.fn((): { data: { [nodeId: string]: SystemOverview } } => ({ data: {} }));

jest.mock('hooks/useClusterOverview', () => ({
  __esModule: true,
  default: () => mockClusterOverview(),
  fetchNodeJvm: jest.fn(),
}));
jest.mock('hooks/useInputsStates', () => ({ fetchInputStates: jest.fn() }));
jest.mock('hooks/useInputTypesDescriptions');
jest.mock('hooks/usePluginList');

const systemOverview: SystemOverview = {
  facility: 'graylog-server',
  codename: 'Noir',
  node_id: 'unknown-node',
  cluster_id: 'cluster-a',
  version: '7.0.0',
  started_at: '2026-12-09T09:00:00.000Z',
  hostname: 'unknown-node.example.org',
  lifecycle: 'running',
  lb_status: 'alive',
  timezone: 'UTC',
  operating_system: 'Linux',
  is_processing: true,
  is_leader: true,
};

const mockUnknownNode = () => asMock(useClusterNode).mockReturnValue({ node: undefined, isNotFound: true });

describe('ShowNodePage', () => {
  it('shows that an unknown node does not exist', async () => {
    mockUnknownNode();
    asMock(useInputTypesDescriptions).mockReturnValue({ data: undefined, isLoading: true, refetch: jest.fn() });
    asMock(usePluginList).mockReturnValue({ pluginList: undefined, isLoading: false });

    render(<ShowNodePage />);

    await screen.findByText('Page not found');

    expect(fetchNodeJvm).not.toHaveBeenCalled();
    expect(fetchInputStates).not.toHaveBeenCalled();
    expect(usePluginList).toHaveBeenCalledWith(undefined);
  });

  it('shows the node when its plugins cannot be loaded', async () => {
    asMock(useClusterNode).mockReturnValue({ node: clusterNode('unknown-node'), isNotFound: false });
    mockClusterOverview.mockReturnValue({ data: { 'unknown-node': systemOverview } });
    asMock(useInputTypesDescriptions).mockReturnValue({ data: {}, isLoading: false, refetch: jest.fn() });
    asMock(usePluginList).mockReturnValue({ pluginList: undefined, isLoading: false });
    asMock(fetchNodeJvm).mockReturnValue(new Promise(() => {}));
    asMock(fetchInputStates).mockReturnValue(new Promise(() => {}));

    render(<ShowNodePage />);

    await screen.findByText(/Node unknown-node/);
  });
});
