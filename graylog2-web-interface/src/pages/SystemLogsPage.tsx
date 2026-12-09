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
import styled from 'styled-components';

import { Row, Col, Button } from 'components/bootstrap';
import { DocumentTitle, Icon, PageHeader, Spinner, Timestamp } from 'components/common';
import useSystemLogs from 'hooks/useSystemLogs';
import useClusterNodes from 'hooks/useClusterNodes';
import Routes from 'routing/Routes';
import useParams from 'routing/useParams';
import useHistory from 'routing/useHistory';
import NotFoundPage from 'pages/NotFoundPage';

const StyledButton = styled(Button)`
  margin-left: 5px;
`;
const DEFAULT_LIMIT = 5000;

const SystemLogsPage = () => {
  const { nodeId } = useParams();
  const history = useHistory();
  const { nodes, isOutdated: isOutdatedNodes } = useClusterNodes();
  const node = nodes?.[nodeId];

  const {
    logs: sysLogs,
    takenAt: taken,
    isLoading: isLoadingLogs,
    isFetching: isReloadingResults,
    refetch,
  } = useSystemLogs(node ? nodeId : undefined, DEFAULT_LIMIT);

  const onCancel = () => {
    history.push(Routes.SYSTEM.CLUSTER.NODES);
  };

  if (!nodes || (!node && isOutdatedNodes)) {
    return <Spinner />;
  }

  if (!node) {
    return <NotFoundPage displayPageLayout={false} />;
  }

  const { short_node_id: shortNodeId, hostname } = node;
  const title = (
    <span>
      The most recent system logs (limited to {DEFAULT_LIMIT}) of node {shortNodeId} / {hostname}
      &nbsp;
      <small>
        Taken at <Timestamp dateTime={taken} />
      </small>
    </span>
  );

  const control = (
    <Col md={12}>
      <div className="pull-left">
        <Button onClick={() => refetch()} disabled={isReloadingResults}>
          <small>Reload&nbsp;</small>
          <Icon name="sync" spin={isReloadingResults} />
        </Button>
        <StyledButton onClick={onCancel}>Back</StyledButton>
      </div>
    </Col>
  );

  const logs = isLoadingLogs ? <Spinner /> : <pre className="threaddump">{sysLogs}</pre>;

  return (
    <DocumentTitle title={`System Logs of node ${shortNodeId} / ${hostname}`}>
      <div>
        <PageHeader title={title} />
        <Row className="content">{control}</Row>
        <Row className="content">
          <Col md={12}>{logs}</Col>
        </Row>
        <Row className="content">{control}</Row>
      </div>
    </DocumentTitle>
  );
};

export default SystemLogsPage;
