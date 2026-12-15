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
import React, { useState, useEffect } from 'react';

import { Input } from 'components/bootstrap';
import { Spinner } from 'components/common';
import useClusterNodes from 'hooks/useClusterNodes';

type Props = {
  global?: boolean;
  node?: string;
  onChange: (type: 'node' | 'global', value: boolean | string | undefined | null) => void;
};

const NodeOrGlobalSelect = ({ global = false, node = undefined, onChange }: Props) => {
  const { nodes, isError } = useClusterNodes();
  const [globalState, setGlobal] = useState(global);
  const [nodeState, setNode] = useState(node);
  const nodeIds = Object.keys(nodes ?? {});
  const onlyNodeId = nodeIds.length === 1 ? nodeIds[0] : undefined;

  useEffect(() => {
    if (!globalState && !node && onlyNodeId) {
      onChange('node', onlyNodeId);
    }
  }, [globalState, node, onlyNodeId, onChange]);

  const _onChangeGlobal = (evt: React.ChangeEvent<HTMLInputElement>) => {
    const isGlobal = evt.target.checked;

    setGlobal(isGlobal);

    if (isGlobal) {
      onChange('node', undefined);
    } else {
      onChange('node', nodeState ?? onlyNodeId);
    }

    onChange('global', isGlobal);
  };

  const _onChangeNode = (evt: React.ChangeEvent<HTMLInputElement>) => {
    setNode(evt.target.value);
    onChange('node', evt.target.value);
  };

  if (!nodes && !isError) {
    return <Spinner />;
  }

  const options = Object.entries(nodes ?? {}).map(([nodeId, { short_node_id, hostname }]) => (
    <option key={nodeId} value={nodeId}>
      {short_node_id} / {hostname}
    </option>
  ));

  const nodeSelect = !globalState ? (
    <Input
      id="node-select"
      type="select"
      label="Node"
      placeholder="placeholder"
      value={node}
      help="On which node should this input start"
      onChange={_onChangeNode}
      required>
      <option key="placeholder" value="">
        Select Node
      </option>
      {options}
    </Input>
  ) : null;

  return (
    <span>
      <Input
        id="global-checkbox"
        type="checkbox"
        label="Global"
        help="Should this input start on all nodes"
        checked={globalState}
        onChange={_onChangeGlobal}
      />
      {nodeSelect}
    </span>
  );
};

export default NodeOrGlobalSelect;
