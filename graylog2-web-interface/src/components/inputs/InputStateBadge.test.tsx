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

import type { InputSummary } from 'hooks/usePaginatedInputs';
import type { InputStates } from 'hooks/useInputsStates';
import { clusterNode } from 'fixtures/clusterNodes';

import InputStateBadge from './InputStateBadge';

const nodes = {
  node1: clusterNode('node1'),
  node2: clusterNode('node2'),
};

describe('InputStateBadge', () => {
  const input: InputSummary = {
    creator_user_id: 'admin',
    node: '',
    name: 'Salesforce',
    created_at: '2026-06-11T00:00:00.000Z',
    global: true,
    attributes: {},
    id: 'input-id',
    title: 'My pull input',
    type: 'org.graylog.enterprise.integrations.salesforce.SalesforceInput',
    content_pack: undefined,
    static_fields: {},
  };

  const inputStatesRunningOnOneNode = (onlyOnePerCluster: boolean): InputStates => ({
    'input-id': {
      node1: {
        state: 'RUNNING',
        id: 'input-id',
        detailed_message: null,
        message_input: input,
        only_one_per_cluster: onlyOnePerCluster,
      },
    },
  });

  it('shows success for global one-per-cluster input running on a single node', async () => {
    render(<InputStateBadge input={input} inputStates={inputStatesRunningOnOneNode(true)} nodes={nodes} />);

    expect(await screen.findByText('1 Running')).toBeInTheDocument();
  });

  it('shows warning for regular global input not running on all nodes', async () => {
    render(<InputStateBadge input={input} inputStates={inputStatesRunningOnOneNode(false)} nodes={nodes} />);

    expect(await screen.findByText('1 Running')).toBeInTheDocument();
  });

  it('waits for the nodes before showing the state', async () => {
    render(<InputStateBadge input={input} inputStates={inputStatesRunningOnOneNode(false)} nodes={undefined} />);

    await screen.findByText('Loading...');

    expect(screen.queryByText('1 Running')).not.toBeInTheDocument();
  });

  it('does not wait for the nodes for an input running on a single node', async () => {
    render(
      <InputStateBadge
        input={{ ...input, global: false }}
        inputStates={inputStatesRunningOnOneNode(false)}
        nodes={undefined}
      />,
    );

    await screen.findByText('Running');
  });

  it('shows the state of a global input when the nodes cannot be loaded', async () => {
    render(
      <InputStateBadge input={input} inputStates={inputStatesRunningOnOneNode(false)} nodes={undefined} isNodesError />,
    );

    await screen.findByText('1 Running');
  });
});
