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

import { Alert, Row, Col } from 'components/bootstrap';
import { DocumentTitle, PageHeader, Spinner, Timestamp } from 'components/common';
import { useProcessBufferDump } from 'hooks/useClusterOverview';
import { useClusterNode } from 'hooks/useClusterNodes';
import useParams from 'routing/useParams';
import NotFoundPage from 'pages/NotFoundPage';

const ProcessBufferDumpPage = () => {
  const { nodeId } = useParams<{ nodeId: string }>();
  const { node, isNotFound } = useClusterNode(nodeId);
  const { dump: processbufferDump, isError } = useProcessBufferDump(node ? nodeId : undefined);

  if (isNotFound) {
    return <NotFoundPage displayPageLayout={false} />;
  }

  if (!node) {
    return <Spinner />;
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

  const dump = processbufferDump ? (
    <pre className="processbufferdump">{JSON.stringify(processbufferDump, null, 2)}</pre>
  ) : (
    <Spinner />
  );
  const content = isError ? <Alert bsStyle="danger">Could not get the process buffer dump.</Alert> : dump;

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
