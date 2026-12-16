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
import styled, { css } from 'styled-components';
import { PluginStore } from 'graylog-web-plugin/plugin';

import usePermissions from 'hooks/usePermissions';
import { Col, Row } from 'components/bootstrap';
import { Spinner } from 'components/common';
import useClusterNodes, { NODES_REFETCH_INTERVAL } from 'hooks/useClusterNodes';
import ClusterTrafficGraph from 'components/cluster/ClusterTrafficGraph';
import GraphDaysContextProvider from 'components/common/Graph/contexts/GraphDaysContextProvider';

const StyledDl = styled.dl`
  margin-bottom: 0;
`;
const StyledH2 = styled.h2(
  ({ theme }) => css`
    margin-bottom: ${theme.spacings.sm};
  `,
);

const Header = () => <StyledH2>Cluster</StyledH2>;

const ClusterInfo = () => {
  const { nodes, clusterId, nodeCount, isError } = useClusterNodes({ refetchInterval: NODES_REFETCH_INTERVAL });

  if (!nodes && !isError) {
    return <Spinner />;
  }

  return (
    <StyledDl className="system-dl">
      <dt>Cluster ID:</dt>
      <dd>{clusterId ?? 'Not available'}</dd>
      <dt>Number of nodes:</dt>
      <dd>{nodes ? nodeCount : 'Not available'}</dd>
    </StyledDl>
  );
};

const LicenseGraphComponent = () => {
  const licensePlugin = PluginStore.exports('license');
  const { isPermitted } = usePermissions();

  return React.createElement(
    (isPermitted(['licenses:read']) && licensePlugin[0]?.TrafficGraphWithLicenseMetrics) || ClusterTrafficGraph,
  );
};

const EnterpriseGraphComponent = () => {
  const licensePlugin = PluginStore.exports('license');
  const { isPermitted } = usePermissions();

  return React.createElement((isPermitted(['licenses:read']) && licensePlugin[0]?.TrafficGraph) || ClusterTrafficGraph);
};

type Props = {
  layout?: 'default' | 'compact';
  children?: React.ReactNode;
  showLicenseGraph?: boolean;
};

const GraylogClusterOverview = ({ layout = 'default', children = null, showLicenseGraph = false }: Props) => {
  if (layout === 'compact') {
    return (
      <GraphDaysContextProvider>
        <Row className="content">
          <Col md={12}>
            <Header />
            <Row>
              <Col md={6}>
                <ClusterInfo />
                <hr />
                {children}
              </Col>
              <Col md={6}>{showLicenseGraph ? <LicenseGraphComponent /> : <EnterpriseGraphComponent />}</Col>
            </Row>
          </Col>
        </Row>
      </GraphDaysContextProvider>
    );
  }

  return (
    <GraphDaysContextProvider>
      <Row className="content">
        <Col md={12}>
          <Header />
          <ClusterInfo />
          <hr />
          {children}
          <Row>
            <Col md={12}>{showLicenseGraph ? <LicenseGraphComponent /> : <EnterpriseGraphComponent />}</Col>
          </Row>
        </Col>
      </Row>
    </GraphDaysContextProvider>
  );
};

export default GraylogClusterOverview;
