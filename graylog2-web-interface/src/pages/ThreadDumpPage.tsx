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
import React, { useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';

import { Row, Col } from 'components/bootstrap';
import { DocumentTitle, PageHeader, Spinner, Timestamp } from 'components/common';
import { fetchThreadDump } from 'hooks/useClusterOverview';
import useClusterNodes from 'hooks/useClusterNodes';
import NotFoundPage from 'pages/NotFoundPage';

const ThreadDumpPage = () => {
  const { nodeId } = useParams();
  const { nodes, isOutdated: isOutdatedNodes } = useClusterNodes();
  const [threadDump, setThreadDump] = useState<string>();
  const node = nodes?.[nodeId];
  const isKnownNode = node !== undefined;

  useEffect(() => {
    if (isKnownNode) {
      fetchThreadDump(nodeId).then((result) => setThreadDump(result));
    }
  }, [nodeId, isKnownNode]);

  if (!nodes || (!node && isOutdatedNodes)) {
    return <Spinner />;
  }

  if (!node) {
    return <NotFoundPage displayPageLayout={false} />;
  }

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
          <Col md={12}>{threadDump ? <pre className="threaddump">{threadDump}</pre> : <Spinner />}</Col>
        </Row>
      </div>
    </DocumentTitle>
  );
};

export default ThreadDumpPage;
