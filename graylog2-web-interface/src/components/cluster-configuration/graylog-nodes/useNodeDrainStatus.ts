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
import { useQuery } from '@tanstack/react-query';

import { ClusterDrain } from '@graylog/server-api';

import usePermissions from 'hooks/usePermissions';

export type PendingDrainWork = {
  name: string;
  pending: number;
};

export type NodeDrainStatus = {
  drained: boolean;
  // What the node still has to finish before it is drained.
  pendingWork: Array<PendingDrainWork>;
};

type DrainStatusResponse = Awaited<ReturnType<typeof ClusterDrain.status>>;

const toNodeDrainStatus = ({ drained, running_inputs, pending_work }: DrainStatusResponse): NodeDrainStatus => ({
  drained,
  pendingWork: [
    ...(running_inputs > 0 ? [{ name: 'Running inputs', pending: running_inputs }] : []),
    ...pending_work.filter(({ pending }) => pending > 0).map(({ name, pending }) => ({ name, pending })),
  ],
});

const fetchNodeDrainStatus = (nodeId: string) =>
  ClusterDrain.status(nodeId, { requestShouldExtendSession: false }).then(toNodeDrainStatus);

type Options = {
  enabled: boolean;
  refetchInterval?: number;
};

/**
 * Fetches the drain status of a draining node. Reading it needs the same permission as starting the drain, so the
 * status is undefined without it, and also while it is loading or could not be fetched.
 */
const useNodeDrainStatus = (
  nodeId: string,
  { enabled, refetchInterval = undefined }: Options,
): { drainStatus: NodeDrainStatus | undefined } => {
  const { isPermitted } = usePermissions();
  const { data } = useQuery({
    queryKey: ['cluster', 'graylog-nodes', nodeId, 'drain-status'],
    queryFn: () => fetchNodeDrainStatus(nodeId),
    enabled: enabled && isPermitted('node:drain'),
    refetchInterval,
    retry: false,
  });

  return { drainStatus: data };
};

export default useNodeDrainStatus;
