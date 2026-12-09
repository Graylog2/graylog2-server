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
import useInputTypes from 'hooks/useInputTypes';
import useInputTypesDescriptions from 'hooks/useInputTypesDescriptions';

import NodeInputsPage from './NodeInputsPage';

jest.mock('routing/useParams', () => () => ({ nodeId: 'unknown-node' }));
jest.mock('hooks/useClusterNodes');
jest.mock('hooks/useInputTypes');
jest.mock('hooks/useInputTypesDescriptions');

const mockNodes = () =>
  asMock(useClusterNodes).mockReturnValue({
    nodes: { 'node-1': clusterNode('node-1') },
    clusterId: 'CLUSTER-A',
    nodeCount: 1,
    isOutdated: false,
  });

describe('NodeInputsPage', () => {
  it('shows that an unknown node does not exist', async () => {
    mockNodes();
    asMock(useInputTypes).mockReturnValue({ data: undefined, isLoading: true, refetch: jest.fn() });
    asMock(useInputTypesDescriptions).mockReturnValue({ data: undefined, isLoading: true, refetch: jest.fn() });

    render(<NodeInputsPage />);

    await screen.findByText('Page not found');
  });
});
