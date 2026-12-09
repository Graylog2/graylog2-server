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
import { fetchNodeJvm } from 'hooks/useClusterOverview';
import { fetchInputStates } from 'hooks/useInputsStates';
import useInputTypesDescriptions from 'hooks/useInputTypesDescriptions';
import usePluginList from 'hooks/usePluginList';

import ShowNodePage from './ShowNodePage';

jest.mock('routing/useParams', () => () => ({ nodeId: 'unknown-node' }));
jest.mock('hooks/useClusterNodes');
jest.mock('hooks/useClusterOverview', () => ({
  __esModule: true,
  default: () => ({ data: {} }),
  fetchNodeJvm: jest.fn(),
}));
jest.mock('hooks/useInputsStates', () => ({ fetchInputStates: jest.fn() }));
jest.mock('hooks/useInputTypesDescriptions');
jest.mock('hooks/usePluginList');

const mockNodes = () =>
  asMock(useClusterNodes).mockReturnValue({
    nodes: { 'node-1': clusterNode('node-1') },
    clusterId: 'CLUSTER-A',
    nodeCount: 1,
    isOutdated: false,
  });

describe('ShowNodePage', () => {
  it('shows that an unknown node does not exist', async () => {
    mockNodes();
    asMock(useInputTypesDescriptions).mockReturnValue({ data: undefined, isLoading: true, refetch: jest.fn() });
    asMock(usePluginList).mockReturnValue({ pluginList: undefined, isLoading: false });

    render(<ShowNodePage />);

    await screen.findByText('Page not found');

    expect(fetchNodeJvm).not.toHaveBeenCalled();
    expect(fetchInputStates).not.toHaveBeenCalled();
    expect(usePluginList).toHaveBeenCalledWith(undefined);
  });
});
