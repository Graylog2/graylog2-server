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
import { act, renderHook, waitFor } from 'wrappedTestingLibrary/hooks';

import { Datanode } from '@graylog/server-api';

import { dataNodes as dataNodeFixtures } from 'fixtures/dataNodes';
import asMock from 'helpers/mocking/AsMock';

import useDataNode from './useDataNode';

jest.mock('@graylog/server-api', () => ({ Datanode: { getDataNode: jest.fn() } }));

const dataNodes = dataNodeFixtures.map((dataNode) => ({
  ...dataNode,
  error_msg: '',
  version_compatible: true,
  datanode_status: 'AVAILABLE' as const,
}));

describe('useDataNode', () => {
  afterEach(() => {
    jest.clearAllMocks();
    jest.useRealTimers();
  });

  it('keeps cached details separate for each node', async () => {
    asMock(Datanode.getDataNode)
      .mockResolvedValueOnce(dataNodes[0])
      .mockResolvedValueOnce(dataNodes[1])
      .mockResolvedValue(dataNodes[0]);
    const { result, rerender } = renderHook(({ nodeId }) => useDataNode(nodeId), {
      initialProps: { nodeId: dataNodes[0].node_id },
    });
    await waitFor(() => expect(result.current.data?.node_id).toBe(dataNodes[0].node_id));
    rerender({ nodeId: dataNodes[1].node_id });
    await waitFor(() => expect(result.current.data?.node_id).toBe(dataNodes[1].node_id));
    rerender({ nodeId: dataNodes[0].node_id });
    expect(result.current.data?.node_id).toBe(dataNodes[0].node_id);
    expect(Datanode.getDataNode).toHaveBeenCalledWith(dataNodes[1].node_id, { requestShouldExtendSession: false });
  });

  it('uses polling requests for periodic refreshes', async () => {
    jest.useFakeTimers();
    asMock(Datanode.getDataNode).mockResolvedValue(dataNodes[0]);
    const { result, unmount } = renderHook(() => useDataNode(dataNodes[0].node_id));
    await waitFor(() => expect(result.current.data?.node_id).toBe(dataNodes[0].node_id));
    asMock(Datanode.getDataNode).mockClear();
    await act(async () => {
      await jest.advanceTimersByTimeAsync(5000);
    });
    expect(Datanode.getDataNode).toHaveBeenCalledWith(dataNodes[0].node_id, { requestShouldExtendSession: false });
    unmount();
  });
});
