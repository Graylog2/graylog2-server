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

import { Button, Alert, Row, Col, Table } from 'components/bootstrap';
import { Link } from 'components/common';
import Routes from 'routing/Routes';
import InputStateBadge from 'components/inputs/InputStateBadge';
import usePermissions from 'hooks/usePermissions';
import useInputsStates from 'hooks/useInputsStates';
import useClusterNodes, { NODES_REFETCH_INTERVAL } from 'hooks/useClusterNodes';
import { TELEMETRY_EVENT_TYPE } from 'logic/telemetry/Constants';

import { useCollectorInputDetails, useCollectorInputMutations } from '../hooks';
import useSendCollectorsTelemetry from '../hooks/useSendCollectorsTelemetry';
import { classifyInputBind } from '../hooks/telemetry-helpers';

const SectionTitle = styled.h3(
  ({ theme }) => css`
    margin-bottom: ${theme.spacings.sm};
  `,
);

type Props = {
  isInitialSetup: boolean;
};

const IngestEndpointStatus = ({ isInitialSetup }: Props) => {
  const { isPermitted } = usePermissions();
  const { createCollectorInput } = useCollectorInputMutations();
  const { collectorInputIds, loadedInputs, unreadableCount, isLoading } = useCollectorInputDetails();
  const { data: inputStates, isLoading: isLoadingInputStates } = useInputsStates({
    enabled: collectorInputIds.length > 0,
  });
  const { nodes, isError: isNodesError } = useClusterNodes({
    refetchInterval: collectorInputIds.length > 0 ? NODES_REFETCH_INTERVAL : undefined,
  });
  const sendTelemetry = useSendCollectorsTelemetry();

  const canCreateInputs = isPermitted([
    'inputs:create',
    'input_types:create:org.graylog.collectors.input.CollectorIngestHttpInput',
  ]);

  const hasInputs = collectorInputIds.length > 0;

  const hasRunningInput = loadedInputs.some((input) => {
    const nodeStates = inputStates?.[input.id];
    if (!nodeStates) return false;

    return Object.values(nodeStates).some((entry) => entry.state === 'RUNNING');
  });

  const handleCreateInput = () => createCollectorInput();

  if (isLoading) {
    return null;
  }

  if (isInitialSetup && !hasInputs) {
    return null;
  }

  return (
    <Row className="content">
      <Col md={12}>
        <SectionTitle>Ingest Inputs</SectionTitle>
        {!isInitialSetup && !hasInputs && (
          <Alert bsStyle="info">
            No Collector ingest input exists. Collectors will not be able to send data until an input is created.
            {canCreateInputs && (
              <>
                {' '}
                <Button bsSize="xsmall" onClick={handleCreateInput}>
                  Create input
                </Button>
              </>
            )}
          </Alert>
        )}
        {loadedInputs.length === 0 && unreadableCount > 0 && (
          <p>
            {unreadableCount} collector ingest {unreadableCount === 1 ? 'input exists' : 'inputs exist'} but you do not
            have permission to view {unreadableCount === 1 ? 'it' : 'them'}.
          </p>
        )}
        {!isLoadingInputStates && !hasRunningInput && loadedInputs.length > 0 && (
          <Alert bsStyle="info">
            Collector ingest inputs exist but none are currently running. Collectors will not be able to send data.
          </Alert>
        )}
        {loadedInputs.length > 0 && (
          <Table condensed>
            <thead>
              <tr>
                <th>Name</th>
                <th>Status</th>
                <th>Bind Address</th>
                <th>Port</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {loadedInputs.map((input) => (
                <tr key={input.id}>
                  <td>{input.title}</td>
                  <td>
                    <InputStateBadge
                      input={input}
                      inputStates={inputStates}
                      nodes={nodes}
                      isNodesError={isNodesError}
                    />
                  </td>
                  <td>{String(input.attributes?.bind_address ?? '')}</td>
                  <td>{String(input.attributes?.port ?? '')}</td>
                  <td>
                    <Link
                      to={`${Routes.SYSTEM.INPUTS}?query=id%3A${input.id}`}
                      onClick={() => {
                        const nodeStates = inputStates?.[input.id];
                        const isRunning = nodeStates
                          ? Object.values(nodeStates).some((entry) => entry.state === 'RUNNING')
                          : false;

                        sendTelemetry(TELEMETRY_EVENT_TYPE.COLLECTORS.SETTINGS.DIAGNOSTICS_OPENED, {
                          app_action_value: 'manage-input-link',
                          input_id: input.id,
                          input_bind_type: classifyInputBind(String(input.attributes?.bind_address ?? '')),
                          input_port: input.attributes?.port,
                          input_running: isRunning,
                        });
                      }}>
                      Manage
                    </Link>
                  </td>
                </tr>
              ))}
            </tbody>
          </Table>
        )}
        {unreadableCount > 0 && loadedInputs.length > 0 && (
          <p>
            {unreadableCount} additional {unreadableCount === 1 ? 'input' : 'inputs'} not visible due to permissions.
          </p>
        )}
      </Col>
    </Row>
  );
};

export default IngestEndpointStatus;
