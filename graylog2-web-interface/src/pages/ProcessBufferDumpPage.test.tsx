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
import { useProcessBufferDump } from 'hooks/useClusterOverview';

import ProcessBufferDumpPage from './ProcessBufferDumpPage';

jest.mock('routing/useParams', () => () => ({ nodeId: 'unknown-node' }));
jest.mock('hooks/useClusterNodes');
jest.mock('hooks/useClusterOverview', () => ({
  useProcessBufferDump: jest.fn(() => ({ dump: undefined, isError: false })),
}));

const mockUnknownNode = () => asMock(useClusterNode).mockReturnValue({ node: undefined, isNotFound: true });

describe('ProcessBufferDumpPage', () => {
  it('shows that an unknown node does not exist', async () => {
    mockUnknownNode();

    render(<ProcessBufferDumpPage />);

    await screen.findByText('Page not found');

    expect(useProcessBufferDump).toHaveBeenCalledWith(undefined);
  });

  it('shows an error when the process buffer dump cannot be loaded', async () => {
    asMock(useClusterNode).mockReturnValue({ node: clusterNode('node-1'), isNotFound: false });
    asMock(useProcessBufferDump).mockReturnValue({ dump: undefined, isError: true });

    render(<ProcessBufferDumpPage />);

    await screen.findByText('Could not get the process buffer dump.');
  });
});
