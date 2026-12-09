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
import { fetchSystemLogs } from 'hooks/useClusterOverview';
import useClusterNodes from 'hooks/useClusterNodes';

import SystemLogsPage from './SystemLogsPage';

jest.mock('routing/useParams', () => () => ({ nodeId: 'node-1' }));
jest.mock('hooks/useClusterOverview', () => ({ fetchSystemLogs: jest.fn() }));
jest.mock('hooks/useClusterNodes');

const node = {
  node_id: 'node-1',
  short_node_id: 'node-1-s',
  cluster_id: 'cluster-a',
  hostname: 'node-1.example.org',
  is_leader: true,
  is_master: true,
  last_seen: '2026-12-09T08:00:00.000Z',
  transport_address: 'http://node-1.example.org:9000/api/',
};

describe('SystemLogsPage', () => {
  beforeEach(() => {
    asMock(useClusterNodes).mockReturnValue({ nodes: { 'node-1': node }, clusterId: 'CLUSTER-A', nodeCount: 1 });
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
});
