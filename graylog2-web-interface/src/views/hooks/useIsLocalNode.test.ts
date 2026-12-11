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
import { renderHook, waitFor, act } from 'wrappedTestingLibrary/hooks';
import { PluginManifest } from 'graylog-web-plugin/plugin';

import { usePlugin } from 'views/test/testPlugins';

import useIsLocalNode, { isLocalNode } from './useIsLocalNode';

describe('useIsLocalNode', () => {
  it('treats nodes as local without the forwarder plugin', async () => {
    const { result } = renderHook(() => useIsLocalNode('node-1'));

    await waitFor(() => expect(result.current.isLocalNode).toBe(true));
  });

  describe('with the forwarder plugin', () => {
    const forwarderCheck = jest.fn<Promise<boolean>, [string]>();

    usePlugin(
      new PluginManifest(
        {},
        {
          // @ts-expect-error only the node check is needed
          forwarder: [{ isLocalNode: forwarderCheck }],
        },
      ),
    );

    it('treats a node as local when the forwarder check fails', async () => {
      forwarderCheck.mockRejectedValue(new Error('Boom'));

      await expect(isLocalNode('node-1')).resolves.toBe(true);
    });

    it('returns the result for the current node only', async () => {
      let resolveFirstCheck: (isLocal: boolean) => void;
      forwarderCheck.mockImplementation((nodeId) =>
        nodeId === 'forwarder-1'
          ? new Promise((resolve) => {
              resolveFirstCheck = resolve;
            })
          : Promise.resolve(true),
      );

      const { result, rerender } = renderHook(({ nodeId }) => useIsLocalNode(nodeId), {
        initialProps: { nodeId: 'forwarder-1' },
      });

      rerender({ nodeId: 'node-1' });
      await waitFor(() => expect(result.current.isLocalNode).toBe(true));

      await act(async () => {
        resolveFirstCheck(false);
      });

      expect(result.current.isLocalNode).toBe(true);
    });

    it('does not keep the result of the previous node while checking the next one', async () => {
      forwarderCheck.mockImplementation((nodeId) =>
        nodeId === 'forwarder-1' ? Promise.resolve(false) : new Promise(() => {}),
      );

      const { result, rerender } = renderHook(({ nodeId }) => useIsLocalNode(nodeId), {
        initialProps: { nodeId: 'forwarder-1' },
      });

      await waitFor(() => expect(result.current.isLocalNode).toBe(false));

      rerender({ nodeId: 'node-1' });

      expect(result.current.isLocalNode).toBeUndefined();
    });
  });
});
