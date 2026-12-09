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

import { DocumentTitle, PageHeader, Spinner } from 'components/common';
import { MetricsComponent } from 'components/metrics';
import useClusterNodes, { type NodesById } from 'hooks/useClusterNodes';
import { useMetricsNames } from 'hooks/useMetrics';
import useQueryParameters from 'routing/useQuery';
import useParams from 'routing/useParams';
import useProductName from 'brand-customization/useProductName';
import NotFoundPage from 'pages/NotFoundPage';

const metricsNamespace = 'org';

const useNodeId = (nodes: NodesById | undefined) => {
  const { nodeId } = useParams();

  // "leader" node ID is a placeholder for leader node, get first leader node ID
  if (nodeId === 'leader' || nodeId === 'master') {
    // `master` is deprecated but we still support it here
    if (nodes === undefined) {
      return undefined;
    }

    const nodeIDs = Object.keys(nodes);
    const leaderNodes = nodeIDs.filter((nodeID) => nodes[nodeID].is_leader);

    return leaderNodes[0] ?? nodeIDs[0];
  }

  return nodeId;
};

const ShowMetricsPage = () => {
  const productName = useProductName();
  const { nodes, isOutdated: isOutdatedNodes } = useClusterNodes();
  const nodeId = useNodeId(nodes);
  const node = nodes?.[nodeId];
  const { data: names, isLoading } = useMetricsNames(node ? nodeId : undefined, metricsNamespace);

  const { filter } = useQueryParameters() as { filter: string };

  if (!nodes || (!node && isOutdatedNodes)) {
    return <Spinner />;
  }

  if (!node) {
    return <NotFoundPage displayPageLayout={false} />;
  }

  if (isLoading) {
    return <Spinner />;
  }

  const title = (
    <span>
      Metrics of node {node.short_node_id} / {node.hostname}
    </span>
  );

  return (
    <DocumentTitle title={`Metrics of node ${node.short_node_id} / ${node.hostname}`}>
      <span>
        <PageHeader title={title}>
          <span>
            All {productName} nodes provide a set of internal metrics for diagnosis, debugging and monitoring. Note that
            you can access all metrics via JMX, too.
            <br />
            This node is reporting a total of {(names || []).length} metrics.
          </span>
        </PageHeader>

        <MetricsComponent names={names} namespace={metricsNamespace} nodeId={nodeId} filter={filter} />
      </span>
    </DocumentTitle>
  );
};

export default ShowMetricsPage;
