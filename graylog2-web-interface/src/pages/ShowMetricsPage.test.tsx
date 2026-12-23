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
import { useMetricsNames } from 'hooks/useMetrics';

import ShowMetricsPage from './ShowMetricsPage';

jest.mock('routing/useParams', () => () => ({ nodeId: 'unknown-node' }));
jest.mock('hooks/useClusterNodes');
jest.mock('hooks/useMetrics', () => ({ useMetricsNames: jest.fn() }));

describe('ShowMetricsPage', () => {
  it('shows that an unknown node does not exist', async () => {
    asMock(useClusterNodes).mockReturnValue({
      nodes: { 'node-1': clusterNode('node-1') },
      clusterId: 'CLUSTER-A',
      nodeCount: 1,
      isError: false,
    });
    asMock(useClusterNode).mockReturnValue({ node: undefined, isNotFound: true });
    asMock(useMetricsNames).mockReturnValue({ data: undefined, isLoading: false });

    render(<ShowMetricsPage />);

    await screen.findByText('Page not found');

    expect(useMetricsNames).toHaveBeenCalledWith(undefined, 'org');
  });
});
