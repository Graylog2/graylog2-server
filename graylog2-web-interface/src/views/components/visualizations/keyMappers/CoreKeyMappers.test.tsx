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
import { renderHook, waitFor } from 'wrappedTestingLibrary/hooks';

import StreamsContext from 'contexts/StreamsContext';
import usePluginEntities from 'hooks/usePluginEntities';
import asMock from 'helpers/mocking/AsMock';

import CoreKeyMappers from './CoreKeyMappers';

const mapperFor = (type: string) => CoreKeyMappers.find((m) => m.type === type)!.useKeyMapper;

jest.mock('hooks/useInputs', () => ({
  useInputs: () => ({ 'input-1': { id: 'input-1', title: 'Syslog UDP' } }),
}));

jest.mock('hooks/useClusterNodes', () => () => ({
  nodes: { 'node-1': { short_node_id: 'abc123', hostname: 'graylog-01' } },
  clusterId: undefined,
  nodeCount: 1,
}));

jest.mock('hooks/usePluginEntities');

const fetchForwarderInputs = jest.fn((ids: Array<string>) =>
  Promise.resolve(ids.map((id) => ({ type: 'forwarder_input', id, title: `Forwarder input ${id}` }))),
);
const fetchForwarderNode = jest.fn((id: string) => Promise.resolve({ id, title: `Forwarder ${id}` }));

describe('CoreKeyMappers', () => {
  const pluginEntities = {
    forwarder: [{ fetchForwarderNode }],
    inputDetailsFetchers: [{ type: 'forwarder_input', fetchDetails: fetchForwarderInputs }],
  };

  const withForwarderPlugin = () =>
    asMock(usePluginEntities).mockImplementation((key: string) => pluginEntities[key] ?? []);

  beforeEach(() => {
    asMock(usePluginEntities).mockReturnValue([]);
  });

  it('resolves stream ids to titles and falls back to the raw id', () => {
    const wrapper = ({ children }: React.PropsWithChildren) => (
      <StreamsContext.Provider value={[{ id: 'stream-1', title: 'All messages' } as any]}>
        {children}
      </StreamsContext.Provider>
    );
    const { result } = renderHook(() => mapperFor('streams')([]), { wrapper });

    expect(result.current('stream-1')).toBe('All messages');
    expect(result.current('unknown')).toBe('unknown');
  });

  it('resolves input ids to titles', () => {
    const { result } = renderHook(() => mapperFor('input')([]));

    expect(result.current('input-1')).toBe('Syslog UDP');
    expect(result.current('missing')).toBe('missing');
  });

  it('resolves forwarder input ids through the forwarder plugin', async () => {
    withForwarderPlugin();
    const { result } = renderHook(() => mapperFor('input')(['input-1', 'fw-input-1']));

    await waitFor(() => expect(result.current('fw-input-1')).toBe('Forwarder input fw-input-1'));

    expect(result.current('input-1')).toBe('Syslog UDP');
    expect(fetchForwarderInputs).toHaveBeenCalledTimes(1);
    expect(fetchForwarderInputs).toHaveBeenCalledWith(['fw-input-1']);
  });

  it('resolves forwarder node ids through the forwarder plugin', async () => {
    withForwarderPlugin();
    const { result } = renderHook(() => mapperFor('node')(['node-1', 'fw-node-1']));

    await waitFor(() => expect(result.current('fw-node-1')).toBe('Forwarder fw-node-1'));

    expect(result.current('node-1')).toBe('abc123 / graylog-01');
  });

  it('formats node ids as "short_node_id / hostname"', () => {
    const { result } = renderHook(() => mapperFor('node')([]));

    expect(result.current('node-1')).toBe('abc123 / graylog-01');
    expect(result.current('missing')).toBe('missing');
  });

  it('resolves priority values to their name', () => {
    const { result } = renderHook(() => mapperFor('priority')([]));

    expect(result.current(0)).toBe('Info');
    expect(result.current(4)).toBe('Critical');
    expect(result.current(99)).toBe('99');
  });
});
