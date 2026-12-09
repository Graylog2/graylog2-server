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
import { useState } from 'react';
import { render, screen, waitFor } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import { asMock } from 'helpers/mocking';
import { clusterNode } from 'fixtures/clusterNodes';
import useClusterNodes from 'hooks/useClusterNodes';

import NodeOrGlobalSelect from './NodeOrGlobalSelect';

jest.mock('hooks/useClusterNodes');

const mockNodes = (...nodeIds: Array<string>) =>
  asMock(useClusterNodes).mockReturnValue({
    nodes: Object.fromEntries(nodeIds.map((nodeId) => [nodeId, clusterNode(nodeId)])),
    clusterId: 'CLUSTER-A',
    nodeCount: nodeIds.length,
    isError: false,
  });

const ControlledSelect = ({ onChange }: { onChange: jest.Mock }) => {
  const [state, setState] = useState<{ global: boolean; node?: string }>({ global: false });

  return (
    <NodeOrGlobalSelect
      global={state.global}
      node={state.node}
      onChange={(type, value) => {
        onChange(type, value);
        setState((cur) => ({ ...cur, [type]: value }));
      }}
    />
  );
};

describe('NodeOrGlobalSelect', () => {
  it('selects the only node of the cluster', async () => {
    mockNodes('node-1');
    const onChange = jest.fn();

    render(<NodeOrGlobalSelect onChange={onChange} />);

    await waitFor(() => expect(onChange).toHaveBeenCalledWith('node', 'node-1'));
  });

  it('does not select a node when the cluster has several nodes', () => {
    mockNodes('node-1', 'node-2');
    const onChange = jest.fn();

    render(<NodeOrGlobalSelect onChange={onChange} />);

    expect(onChange).not.toHaveBeenCalled();
  });

  it('keeps a selected node', () => {
    mockNodes('node-1');
    const onChange = jest.fn();

    render(<NodeOrGlobalSelect onChange={onChange} node="node-1" />);

    expect(onChange).not.toHaveBeenCalled();
  });

  it('selects the only node again after unchecking global', async () => {
    mockNodes('node-1');
    const onChange = jest.fn();

    render(<ControlledSelect onChange={onChange} />);

    const globalCheckbox = await screen.findByRole('checkbox', { name: /global/i });
    await userEvent.click(globalCheckbox);

    expect(onChange).toHaveBeenLastCalledWith('global', true);
    expect(onChange).toHaveBeenCalledWith('node', undefined);

    onChange.mockClear();
    await userEvent.click(globalCheckbox);

    expect(onChange).toHaveBeenCalledWith('node', 'node-1');
    expect(onChange).not.toHaveBeenCalledWith('node', 'placeholder');
    expect(await screen.findByRole('combobox', { name: /node/i })).toHaveValue('node-1');
  });

  it('restores the selected node after unchecking global', async () => {
    mockNodes('node-1', 'node-2');
    const onChange = jest.fn();

    render(<ControlledSelect onChange={onChange} />);

    await userEvent.selectOptions(await screen.findByRole('combobox', { name: /node/i }), 'node-2');
    const globalCheckbox = screen.getByRole('checkbox', { name: /global/i });
    await userEvent.click(globalCheckbox);
    onChange.mockClear();
    await userEvent.click(globalCheckbox);

    expect(onChange).toHaveBeenCalledWith('node', 'node-2');
    expect(await screen.findByRole('combobox', { name: /node/i })).toHaveValue('node-2');
  });

  it('offers starting the input globally when the nodes cannot be loaded', async () => {
    asMock(useClusterNodes).mockReturnValue({ nodes: undefined, clusterId: undefined, nodeCount: 0, isError: true });

    render(<NodeOrGlobalSelect onChange={jest.fn()} />);

    await screen.findByRole('checkbox', { name: /global/i });
  });
});
