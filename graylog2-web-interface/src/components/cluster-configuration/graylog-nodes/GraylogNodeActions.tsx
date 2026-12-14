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
import React, { useState } from 'react';

import { LinkContainer, ConfirmDialog, IfPermitted } from 'components/common';
import { MoreActions } from 'components/common/EntityDataTable';
import { MenuItem } from 'components/bootstrap';
import Routes from 'routing/Routes';
import HideOnCloud from 'util/conditional/HideOnCloud';
import { startDraining } from 'api/system-drain';
import { overrideLoadBalancerStatus } from 'api/system-load-balancer';
import { pauseProcessing, resumeProcessing } from 'api/system-processing';

import { LOAD_BALANCER_STATUS } from './fetchClusterGraylogNodes';
import type { ClusterGraylogNode as GraylogNode, LoadBalancerStatus } from './fetchClusterGraylogNodes';

type Props = {
  node: GraylogNode;
};

const GraylogNodeActions = ({ node }: Props) => {
  const [showMessageProcessingModal, setShowMessageProcessingModal] = useState<boolean>(false);
  const [loadBalancerStatusToConfirm, setLoadBalancerStatusToConfirm] = useState<LoadBalancerStatus | undefined>(
    undefined,
  );
  const [showDrainModal, setShowDrainModal] = useState<boolean>(false);

  const nodeName = `${node.short_node_id} / ${node.hostname}`;
  const isDraining = node.is_draining ?? false;

  const toggleMessageProcessing = () => {
    if (node.is_processing) {
      pauseProcessing(node.node_id);
    } else {
      resumeProcessing(node.node_id);
    }
    setShowMessageProcessingModal(false);
  };

  const updateLoadBalancerStatus = (status: LoadBalancerStatus) => {
    overrideLoadBalancerStatus(node.node_id, status);
    setLoadBalancerStatusToConfirm(undefined);
  };

  const drainNode = () => {
    startDraining(node.node_id);
    setShowDrainModal(false);
  };

  return (
    <>
      <MoreActions>
        <IfPermitted permissions="processing:changestate">
          <MenuItem onSelect={() => setShowMessageProcessingModal(true)}>
            {node.is_processing ? 'Pause' : 'Resume'} message processing
          </MenuItem>
        </IfPermitted>
        {!isDraining && (
          <IfPermitted permissions="lbstatus:change">
            {node.lb_status === LOAD_BALANCER_STATUS.ALIVE ? (
              <MenuItem onSelect={() => setLoadBalancerStatusToConfirm(LOAD_BALANCER_STATUS.DEAD)}>
                Override load balancer status to DEAD
              </MenuItem>
            ) : (
              <MenuItem onSelect={() => setLoadBalancerStatusToConfirm(LOAD_BALANCER_STATUS.ALIVE)}>
                Override load balancer status to ALIVE
              </MenuItem>
            )}
          </IfPermitted>
        )}
        {!isDraining && (
          // Only a restart ends drain mode, which Cloud customers cannot do themselves.
          <HideOnCloud>
            <IfPermitted permissions="node:drain">
              <MenuItem onSelect={() => setShowDrainModal(true)}>Drain node</MenuItem>
            </IfPermitted>
          </HideOnCloud>
        )}
        <IfPermitted permissions={['processing:changestate', 'lbstatus:change', 'node:drain']} anyPermissions>
          <IfPermitted permissions={['inputs:read', 'threads:dump']} anyPermissions>
            <MenuItem divider />
          </IfPermitted>
        </IfPermitted>
        <LinkContainer to={Routes.SYSTEM.METRICS(node.node_id)}>
          <MenuItem>Metrics</MenuItem>
        </LinkContainer>
        <HideOnCloud>
          <IfPermitted permissions="inputs:read">
            <LinkContainer to={Routes.node_inputs(node.node_id)}>
              <MenuItem>Local message inputs</MenuItem>
            </LinkContainer>
          </IfPermitted>
        </HideOnCloud>
        <IfPermitted permissions="threads:dump">
          <LinkContainer to={Routes.SYSTEM.THREADDUMP(node.node_id)}>
            <MenuItem>Get thread dump</MenuItem>
          </LinkContainer>
        </IfPermitted>
        <IfPermitted permissions="processbuffer:dump">
          <LinkContainer to={Routes.SYSTEM.PROCESSBUFFERDUMP(node.node_id)}>
            <MenuItem>Get process-buffer dump</MenuItem>
          </LinkContainer>
        </IfPermitted>
        <IfPermitted permissions="loggersmessages:read">
          <LinkContainer to={Routes.SYSTEM.SYSTEMLOGS(node.node_id)}>
            <MenuItem>Get recent system log messages</MenuItem>
          </LinkContainer>
        </IfPermitted>
      </MoreActions>
      {showMessageProcessingModal && (
        <ConfirmDialog
          show
          onConfirm={toggleMessageProcessing}
          onCancel={() => setShowMessageProcessingModal(false)}
          title="Message Processing">
          <>
            You are about to <b>{node.is_processing ? 'pause' : 'resume'}</b> message processing in <b>{nodeName}</b>{' '}
            node. Are you sure?
          </>
        </ConfirmDialog>
      )}
      {loadBalancerStatusToConfirm && (
        <ConfirmDialog
          show
          onConfirm={() => updateLoadBalancerStatus(loadBalancerStatusToConfirm)}
          onCancel={() => setLoadBalancerStatusToConfirm(undefined)}
          title="Load Balancer">
          <>
            You are about to change the load balancer status for <b>{nodeName}</b> node to{' '}
            <b>{loadBalancerStatusToConfirm}</b>. Are you sure?
          </>
        </ConfirmDialog>
      )}
      {showDrainModal && (
        <ConfirmDialog
          show
          onConfirm={drainNode}
          onCancel={() => setShowDrainModal(false)}
          title="Drain Node"
          btnConfirmText="Drain node">
          <>
            <p>
              You are about to drain <b>{nodeName}</b>. The node will report itself as <b>DEAD</b> to load balancers,
              stop its inputs and take no new jobs, but it keeps processing the messages in its journals.
            </p>
            <p>Drain mode can only be ended by restarting the node. Are you sure?</p>
          </>
        </ConfirmDialog>
      )}
    </>
  );
};

export default GraylogNodeActions;
