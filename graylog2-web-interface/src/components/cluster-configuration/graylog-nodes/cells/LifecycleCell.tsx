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

import type { ClusterGraylogNode } from '../fetchClusterGraylogNodes';
import { MetricsColumn, MetricsRow } from '../../shared-components/NodeMetricsLayout';

const DRAINING = 'DRAINING';

const labelStyle = (lifecycleStatus: string) => {
  if (lifecycleStatus === 'RUNNING') {
    return 'success';
  }

  // Draining is an intended state on the way to removing a node, not a problem.
  return lifecycleStatus === DRAINING ? 'info' : 'warning';
};

type Props = {
  node: ClusterGraylogNode;
};

const LifecycleCell = ({ node }: Props) => {
  const lifecycleStatus = node.lifecycle?.toUpperCase();

  if (!lifecycleStatus) {
    return null;
  }

  // A draining node stays PAUSED while its message processing is paused, so drain mode is shown separately then.
  const showDrainingLabel = node.is_draining && lifecycleStatus !== DRAINING;

  return (
    <MetricsColumn>
      <MetricsRow>
        <Label bsStyle={labelStyle(lifecycleStatus)} bsSize="xs" title={lifecycleStatus} aria-label={lifecycleStatus}>
          {lifecycleStatus}
        </Label>
        {showDrainingLabel && (
          <Label bsStyle="info" bsSize="xs" title={DRAINING} aria-label={DRAINING}>
            {DRAINING}
          </Label>
        )}
      </MetricsRow>
    </MetricsColumn>
  );
};

export default LifecycleCell;
