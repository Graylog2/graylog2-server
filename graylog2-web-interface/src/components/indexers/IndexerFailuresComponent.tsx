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
import React, { useMemo } from 'react';
import numeral from 'numeral';
import moment from 'moment';
import styled from 'styled-components';

import { LinkContainer, Spinner } from 'components/common';
import { Alert, Col, Row, Button } from 'components/bootstrap';
import DocsHelper from 'util/DocsHelper';
import Routes from 'routing/Routes';
import { DocumentationLink } from 'components/support';
import useIndexerFailuresCount from 'components/indexers/hooks/useIndexerFailuresCount';

const Header = styled.div`
  display: flex;
  justify-content: space-between;
`;

const formatTextForFailureCount = (count: number) => {
  if (count === 0) {
    return 'No failed indexing attempts in the last 24 hours.';
  }

  return <strong>There were {numeral(count).format('0,0')} failed indexing attempts in the last 24 hours.</strong>;
};

const IndexerFailuresComponent = () => {
  const since = useMemo(() => moment().subtract(24, 'hours').format('YYYY-MM-DDTHH:mm:ss.SSS'), []);
  const { data: total, isLoading } = useIndexerFailuresCount(since);

  const failuresSummary =
    total !== undefined ? (
      <Alert bsStyle={total === 0 ? 'success' : 'danger'}>
        {formatTextForFailureCount(total)}

        <LinkContainer to={Routes.SYSTEM.INDICES.FAILURES}>
          <Button bsStyle="default" bsSize="xs" className="pull-right">
            Show errors
          </Button>
        </LinkContainer>
      </Alert>
    ) : null;

  return (
    <Row className="content">
      <Col md={12}>
        <Header>
          <h2>Indexer failures</h2>
          <DocumentationLink
            page={DocsHelper.PAGES.INDEXER_FAILURES}
            text="Indexer failures documentation"
            displayIcon
          />
        </Header>
        <p className="description">
          Every message that was not successfully indexed will be logged as an indexer failure.
        </p>
        {isLoading ? <Spinner /> : failuresSummary}
      </Col>
    </Row>
  );
};

export default IndexerFailuresComponent;
