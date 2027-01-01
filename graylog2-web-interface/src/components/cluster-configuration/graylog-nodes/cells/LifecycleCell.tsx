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

import { Label } from 'components/bootstrap';
import { Tooltip } from 'components/common';
import { formatNumber } from 'util/NumberFormatting';

import type { ClusterGraylogNode } from '../fetchClusterGraylogNodes';
import useNodeDrainStatus from '../useNodeDrainStatus';
import type { NodeDrainStatus } from '../useNodeDrainStatus';
import { MetricsColumn, MetricsRow } from '../../shared-components/NodeMetricsLayout';

const DRAINING = 'DRAINING';
const DRAINED = 'DRAINED';

const drainTooltip = ({ drained, pendingWork }: NodeDrainStatus) => {
  if (drained) {
    return 'The node is drained and can be shut down.';
  }

  if (pendingWork.length === 0) {
    return undefined;
  }

  return (
    <>
      <div>Still pending:</div>
      {pendingWork.map(({ name, pending }) => (
        <div key={name}>
          {name}: {formatNumber(pending)}
        </div>
      ))}
    </>
  );
};

type DrainLabelProps = {
  drainStatus: NodeDrainStatus | undefined;
};

const DrainLabel = ({ drainStatus }: DrainLabelProps) => {
  const drained = drainStatus?.drained ?? false;
  const text = drained ? DRAINED : DRAINING;
  const tooltip = drainStatus ? drainTooltip(drainStatus) : undefined;
  // Draining is an intended state on the way to removing a node, not a problem. A drained node waits to be shut down.
  const label = (
    <Label bsStyle={drained ? 'warning' : 'info'} bsSize="xs" title={tooltip ? undefined : text} aria-label={text}>
      {text}
    </Label>
  );

  if (!tooltip) {
    return label;
  }

  return (
    <Tooltip label={tooltip} withArrow position="bottom">
      <span>{label}</span>
    </Tooltip>
  );
};

type Props = {
  node: ClusterGraylogNode;
  refetchInterval?: number;
};

const LifecycleCell = ({ node, refetchInterval = undefined }: Props) => {
  const lifecycleStatus = node.lifecycle?.toUpperCase();
  const isDraining = node.is_draining === true || lifecycleStatus === DRAINING;
  const { drainStatus } = useNodeDrainStatus(node.node_id, { enabled: isDraining, refetchInterval });

  if (!lifecycleStatus) {
    return null;
  }

  // A draining node stays PAUSED while its message processing is paused, so drain mode is shown next to it then.
  const showLifecycleLabel = lifecycleStatus !== DRAINING;

  return (
    <MetricsColumn>
      <MetricsRow>
        {showLifecycleLabel && (
          <Label
            bsStyle={lifecycleStatus === 'RUNNING' ? 'success' : 'warning'}
            bsSize="xs"
            title={lifecycleStatus}
            aria-label={lifecycleStatus}>
            {lifecycleStatus}
          </Label>
        )}
        {isDraining && <DrainLabel drainStatus={drainStatus} />}
      </MetricsRow>
    </MetricsColumn>
  );
};

export default LifecycleCell;
