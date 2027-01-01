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
import userEvent from '@testing-library/user-event';

import { asMock } from 'helpers/mocking';

import LifecycleCell from './LifecycleCell';

import type { ClusterGraylogNode } from '../fetchClusterGraylogNodes';
import useNodeDrainStatus from '../useNodeDrainStatus';

jest.mock('../useNodeDrainStatus');

const node: ClusterGraylogNode = {
  id: 'a853111d-85ce-42c0-bc6d-22f7f0fecbb4',
  node_id: 'a853111d-85ce-42c0-bc6d-22f7f0fecbb4',
  short_node_id: 'a853553d',
  hostname: 'localhost',
  is_leader: true,
  is_processing: true,
  lifecycle: 'running',
  metrics: {},
};

const drainingNode: ClusterGraylogNode = { ...node, lifecycle: 'DRAINING', is_draining: true };

describe('LifecycleCell', () => {
  beforeEach(() => {
    asMock(useNodeDrainStatus).mockReturnValue({ drainStatus: undefined });
  });

  it('shows the lifecycle', async () => {
    render(<LifecycleCell node={node} refetchInterval={10000} />);

    await screen.findByText('RUNNING');
    expect(screen.queryByText('DRAINING')).not.toBeInTheDocument();
    expect(useNodeDrainStatus).toHaveBeenCalledWith(node.node_id, { enabled: false, refetchInterval: 10000 });
  });

  it('shows what a draining node still has to finish', async () => {
    asMock(useNodeDrainStatus).mockReturnValue({
      drainStatus: {
        drained: false,
        pendingWork: [
          { name: 'Running inputs', pending: 1 },
          { name: 'Message processing', pending: 1234 },
        ],
      },
    });
    render(<LifecycleCell node={drainingNode} refetchInterval={10000} />);

    expect(await screen.findAllByText('DRAINING')).toHaveLength(1);
    expect(useNodeDrainStatus).toHaveBeenCalledWith(node.node_id, { enabled: true, refetchInterval: 10000 });

    await userEvent.hover(screen.getByText('DRAINING'));

    await screen.findByText('Still pending:');
    await screen.findByText('Running inputs: 1');
    await screen.findByText('Message processing: 1,234');
  });

  it('shows a drained node', async () => {
    asMock(useNodeDrainStatus).mockReturnValue({ drainStatus: { drained: true, pendingWork: [] } });
    render(<LifecycleCell node={drainingNode} />);

    await userEvent.hover(await screen.findByText('DRAINED'));

    await screen.findByText(/can be shut down/);
    expect(screen.queryByText('DRAINING')).not.toBeInTheDocument();
  });

  it('shows drain mode of a draining node whose message processing is paused', async () => {
    asMock(useNodeDrainStatus).mockReturnValue({ drainStatus: { drained: true, pendingWork: [] } });
    render(<LifecycleCell node={{ ...node, lifecycle: 'PAUSED', is_processing: false, is_draining: true }} />);

    await screen.findByText('PAUSED');
    await screen.findByText('DRAINED');
  });

  it('shows a draining node without its drain status', async () => {
    // E.g. because the user may not read it, or it could not be fetched.
    render(<LifecycleCell node={drainingNode} />);

    await userEvent.hover(await screen.findByText('DRAINING'));

    expect(screen.queryByText('Still pending:')).not.toBeInTheDocument();
  });
});
