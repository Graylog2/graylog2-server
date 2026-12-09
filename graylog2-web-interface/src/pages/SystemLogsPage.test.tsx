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
import { render, screen, waitFor } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import { asMock } from 'helpers/mocking';
import { clusterNode } from 'fixtures/clusterNodes';
import { fetchSystemLogs } from 'hooks/useClusterOverview';
import useClusterNodes from 'hooks/useClusterNodes';

import SystemLogsPage from './SystemLogsPage';

jest.mock('routing/useParams', () => () => ({ nodeId: 'node-1' }));
jest.mock('hooks/useClusterOverview', () => ({ fetchSystemLogs: jest.fn() }));
jest.mock('hooks/useClusterNodes');

const node = clusterNode('node-1', { short_node_id: 'node-1-s', is_leader: true, is_master: true });

describe('SystemLogsPage', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    asMock(useClusterNodes).mockReturnValue({
      nodes: { 'node-1': node },
      clusterId: 'CLUSTER-A',
      nodeCount: 1,
      isOutdated: false,
    });
  });

  it('shows the system logs of the node', async () => {
    asMock(fetchSystemLogs).mockResolvedValue('First log line');

    render(<SystemLogsPage />);

    await screen.findByText('First log line');

    expect(fetchSystemLogs).toHaveBeenCalledWith('node-1', 5000);
  });

  it('disables reloading while the logs are loading', async () => {
    let resolveLogs: (logs: string) => void;
    asMock(fetchSystemLogs)
      .mockResolvedValueOnce('First log line')
      .mockReturnValueOnce(
        new Promise((resolve) => {
          resolveLogs = resolve;
        }),
      );

    render(<SystemLogsPage />);

    await screen.findByText('First log line');
    const [reloadButton] = screen.getAllByRole('button', { name: /reload/i });
    await userEvent.click(reloadButton);

    await waitFor(() => expect(reloadButton).toBeDisabled());

    resolveLogs('Second log line');

    await screen.findByText('Second log line');

    expect(reloadButton).toBeEnabled();
  });

  it.each([
    ['empty', () => asMock(fetchSystemLogs).mockResolvedValue('')],
    ['failed', () => asMock(fetchSystemLogs).mockRejectedValue(new Error('Boom'))],
  ])('stops loading when the logs are %s', async (_case, mockLogs) => {
    mockLogs();

    render(<SystemLogsPage />);

    await screen.findByText(/most recent system logs/i);
    await waitFor(() => expect(fetchSystemLogs).toHaveBeenCalled());

    await expect(screen.findByText('Loading...', {}, { timeout: 500 })).rejects.toThrow();
  });

  it('shows that an unknown node does not exist without requesting its logs', async () => {
    asMock(useClusterNodes).mockReturnValue({ nodes: {}, clusterId: undefined, nodeCount: 0, isOutdated: false });

    render(<SystemLogsPage />);

    await screen.findByText('Page not found');

    expect(fetchSystemLogs).not.toHaveBeenCalled();
  });

  it('waits for outdated nodes before deciding that a node does not exist', async () => {
    asMock(useClusterNodes).mockReturnValue({ nodes: {}, clusterId: undefined, nodeCount: 0, isOutdated: true });

    render(<SystemLogsPage />);

    await screen.findByText('Loading...');

    expect(screen.queryByText('Page not found')).not.toBeInTheDocument();
  });
});
