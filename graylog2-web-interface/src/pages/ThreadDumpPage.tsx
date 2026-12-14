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
import { useParams } from 'react-router-dom';

import { Alert, Row, Col } from 'components/bootstrap';
import { DocumentTitle, PageHeader, Spinner, Timestamp } from 'components/common';
import { useThreadDump } from 'hooks/useClusterOverview';
import { useClusterNode } from 'hooks/useClusterNodes';
import NotFoundPage from 'pages/NotFoundPage';

const ThreadDumpPage = () => {
  const { nodeId } = useParams();
  const { node, isNotFound } = useClusterNode(nodeId);
  const { dump: threadDump, isError } = useThreadDump(node ? nodeId : undefined);

  if (isNotFound) {
    return <NotFoundPage displayPageLayout={false} />;
  }

  if (!node) {
    return <Spinner />;
  }

  const content = isError ? (
    <Alert bsStyle="danger">Could not get the thread dump.</Alert>
  ) : (
    <pre className="threaddump">{threadDump}</pre>
  );

  return (
    <DocumentTitle title={`Thread dump of node ${node.short_node_id} / ${node.hostname}`}>
      <div>
        <PageHeader
          title={
            <span>
              Thread dump of node {node.short_node_id} / {node.hostname}
              &nbsp;
              <small>
                Taken at <Timestamp dateTime={new Date()} />
              </small>
            </span>
          }
        />
        <Row className="content">
          <Col md={12}>{threadDump || isError ? content : <Spinner />}</Col>
        </Row>
      </div>
    </DocumentTitle>
  );
};

export default ThreadDumpPage;
