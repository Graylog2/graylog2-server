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

import LifecycleCell from './LifecycleCell';

import type { ClusterGraylogNode } from '../fetchClusterGraylogNodes';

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

describe('LifecycleCell', () => {
  it('shows the lifecycle', async () => {
    render(<LifecycleCell node={node} />);

    await screen.findByText('RUNNING');
    expect(screen.queryByText('DRAINING')).not.toBeInTheDocument();
  });

  it('shows a draining node', async () => {
    render(<LifecycleCell node={{ ...node, lifecycle: 'DRAINING', is_draining: true }} />);

    expect(await screen.findAllByText('DRAINING')).toHaveLength(1);
  });

  it('shows drain mode of a draining node whose message processing is paused', async () => {
    render(<LifecycleCell node={{ ...node, lifecycle: 'PAUSED', is_processing: false, is_draining: true }} />);

    await screen.findByText('PAUSED');
    await screen.findByText('DRAINING');
  });
});
