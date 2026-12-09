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
import React from 'react';
import { useQuery } from '@tanstack/react-query';

import { Row, Col } from 'components/bootstrap';
import { DocumentTitle, PageHeader, Spinner, Timestamp } from 'components/common';
import { fetchProcessBufferDump } from 'hooks/useClusterOverview';
import useClusterNodes from 'hooks/useClusterNodes';
import useParams from 'routing/useParams';
import NotFoundPage from 'pages/NotFoundPage';

const ProcessBufferDumpPage = () => {
  const { nodeId } = useParams<{ nodeId: string }>();
  const { nodes, isOutdated: isOutdatedNodes } = useClusterNodes();
  const node = nodes?.[nodeId];
  const { data: processbufferDump } = useQuery({
    queryKey: ['processBufferDump', nodeId],
    queryFn: () => fetchProcessBufferDump(nodeId),
    enabled: node !== undefined,
  });

  if (!nodes || (!node && isOutdatedNodes)) {
    return <Spinner />;
  }

  if (!node) {
    return <NotFoundPage displayPageLayout={false} />;
  }

  const title = (
    <span>
      Process-buffer dump of node {node.short_node_id} / {node.hostname}
      &nbsp;
      <small>
        Taken at <Timestamp dateTime={new Date()} />{' '}
      </small>
    </span>
  );

  const content = processbufferDump ? (
    <pre className="processbufferdump">{JSON.stringify(processbufferDump, null, 2)}</pre>
  ) : (
    <Spinner />
  );

  return (
    <DocumentTitle title={`Process-buffer dump of node ${node.short_node_id} / ${node.hostname}`}>
      <div>
        <PageHeader title={title} />
        <Row className="content">
          <Col md={12}>{content}</Col>
        </Row>
      </div>
    </DocumentTitle>
  );
};

export default ProcessBufferDumpPage;
