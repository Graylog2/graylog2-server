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

import { OverlayTrigger, LinkToNode, Spinner } from 'components/common';
import { Badge } from 'components/bootstrap';
import type { BadgeColor } from 'components/bootstrap/Badge';
import InputStateComparator from 'logic/inputs/InputStateComparator';
import type { NodesById } from 'hooks/useClusterNodes';
import type { InputSummary } from 'hooks/usePaginatedInputs';
import type { InputStates } from 'hooks/useInputsStates';
import StringUtils from 'util/StringUtils';

type Props = {
  input: InputSummary;
  inputStates?: InputStates;
  nodes: NodesById | undefined;
  isNodesError?: boolean;
};

const comparator = new InputStateComparator();

const getBadgeColorForState = (
  sortedStates,
  input: InputSummary,
  nodes: NodesById | undefined,
  isOnlyOnePerCluster: boolean,
): BadgeColor => {
  const nodesWithKnownState = sortedStates.reduce((numberOfNodes, state) => numberOfNodes + state.count, 0);

  if (input.global && !isOnlyOnePerCluster && nodes && nodesWithKnownState !== Object.keys(nodes).length) {
    return 'warning';
  }

  const { state } = sortedStates[0];
  switch (state) {
    case 'RUNNING':
      return 'success';
    case 'FAILED':
      return 'danger';
    case 'STOPPED':
      return 'warning';
    case 'STARTING':
      return 'primary';
    default:
      return 'warning';
  }
};

const getTextForState = (sortedStates, input: InputSummary) =>
  StringUtils.toTitleCase(
    input.global ? sortedStates.map((state) => `${state.count} ${state.state}`).join(', ') : sortedStates[0].state,
  );

const InputStateBadge = ({ input, inputStates = undefined, nodes, isNodesError = false }: Props) => {
  const isLoading = !inputStates || (input.global && !nodes && !isNodesError);

  if (isLoading) {
    return <Spinner />;
  }

  const inputId = input.id;
  const sortedInputStates = {};

  if (inputStates[inputId]) {
    Object.keys(inputStates[inputId]).forEach((node) => {
      const { state } = inputStates[inputId][node];

      if (!sortedInputStates[state]) {
        sortedInputStates[state] = [];
      }

      sortedInputStates[state].push(node);
    });
  }

  const sorted = Object.keys(sortedInputStates)
    .sort(comparator.compare.bind(comparator))
    .map((state) => ({
      state: state,
      count: sortedInputStates[state].length,
    }));

  const isOnlyOnePerCluster = Object.values(inputStates[inputId] ?? {}).some(
    (nodeState) => nodeState.only_one_per_cluster,
  );

  if (sorted.length > 0) {
    const popOverText = sorted.map((state) =>
      sortedInputStates[state.state].map((node) => (
        <small key={`${input.id}-state-${state.state}-node-${node}`}>
          <LinkToNode nodeId={node} />: {StringUtils.toTitleCase(state.state)}
          <br />
        </small>
      )),
    );

    return (
      <OverlayTrigger
        trigger="hover"
        placement="bottom"
        overlay={popOverText}
        rootClose
        title={`Input States for ${input.title}`}>
        <Badge
          color={getBadgeColorForState(sorted, input, nodes, isOnlyOnePerCluster)}
          variant="light"
          dot
          style={{ cursor: 'pointer' }}>
          {getTextForState(sorted, input)}
        </Badge>
      </OverlayTrigger>
    );
  }

  const text = StringUtils.toTitleCase(input.global || input.node === undefined ? '0 RUNNING' : 'NOT RUNNING');

  return (
    <Badge color="warning" variant="light" dot>
      {text}
    </Badge>
  );
};

export default InputStateBadge;
