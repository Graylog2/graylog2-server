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
import useClusterNodes, { useClusterNode } from 'hooks/useClusterNodes';
import { fetchInput } from 'hooks/useInputs';

import ExtractorsPage from './ExtractorsPage';

jest.mock('routing/useParams', () => () => ({ inputId: 'input-1', nodeId: 'unknown-node' }));
jest.mock('hooks/useClusterNodes');
jest.mock('hooks/useInputs', () => ({ fetchInput: jest.fn() }));

const mockNodes = () =>
  asMock(useClusterNodes).mockReturnValue({
    nodes: { 'node-1': clusterNode('node-1') },
    clusterId: 'CLUSTER-A',
    nodeCount: 1,
    isError: false,
  });

const mockUnknownNode = () => asMock(useClusterNode).mockReturnValue({ node: undefined, isNotFound: true });

describe('ExtractorsPage', () => {
  it('shows that an unknown node does not exist', async () => {
    mockNodes();
    mockUnknownNode();
    asMock(fetchInput).mockReturnValue(new Promise(() => {}));

    render(<ExtractorsPage />);

    await screen.findByText('Page not found');
  });
});
