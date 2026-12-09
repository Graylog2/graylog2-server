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

import { SystemCluster } from '@graylog/server-api';

import type { StubResponse } from 'util/UtilityTypes';

export type NodeInfo = StubResponse<typeof SystemCluster.nodes>['nodes'][number];
export type NodesById = { [nodeId: string]: NodeInfo };

type ClusterNodes = {
  nodes: NodesById | undefined;
  clusterId: string | undefined;
  nodeCount: number;
};

type Options = {
  refetchInterval?: number;
};

export const CLUSTER_NODES_QUERY_KEY = ['system', 'cluster', 'nodes'];
export const NODES_REFETCH_INTERVAL = 5000;

const fetchClusterNodes = (): Promise<NodesById> =>
  SystemCluster.nodes({ requestShouldExtendSession: false }).then(({ nodes }) =>
    Object.fromEntries((nodes ?? []).map((node) => [node.node_id, node])),
  );

const clusterIdOf = (nodes: NodesById) =>
  Object.values(nodes)
    .find((node) => node.cluster_id)
    ?.cluster_id.toUpperCase();

const useClusterNodes = ({ refetchInterval }: Options = {}): ClusterNodes => {
  const { data: nodes } = useQuery({
    queryKey: CLUSTER_NODES_QUERY_KEY,
    queryFn: fetchClusterNodes,
    staleTime: NODES_REFETCH_INTERVAL,
    refetchInterval,
  });

  return {
    nodes,
    clusterId: nodes ? clusterIdOf(nodes) : undefined,
    nodeCount: nodes ? Object.keys(nodes).length : 0,
  };
};

export default useClusterNodes;
