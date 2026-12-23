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
import { ClusterInputState } from '@graylog/server-api';

import { fetchInputStates } from 'hooks/useInputsStates';
import type { InputStateByNode } from 'hooks/useInputsStates';

const POLL_INTERVAL_MS = 500;
const TIMEOUT_MS = 10000;

export class InputStartError extends Error {}

const wait = (ms: number) =>
  new Promise<void>((resolve) => {
    setTimeout(resolve, ms);
  });

const lastFailures = (nodeStates: InputStateByNode = {}) =>
  Object.fromEntries(Object.entries(nodeStates).map(([node, { last_failed_at }]) => [node, last_failed_at]));

const failureMessage = (nodeStates: InputStateByNode, failedBefore: Record<string, string | null | undefined>) => {
  const failed = Object.entries(nodeStates).find(
    ([node, { state, last_failed_at }]) =>
      (state === 'FAILED' || state === 'FAILING') && last_failed_at !== failedBefore[node],
  );

  if (!failed) {
    return undefined;
  }

  return failed[1].detailed_message || 'The input failed to start.';
};

const startInputAndConfirm = async (inputId: string) => {
  const failedBefore = lastFailures((await fetchInputStates())[inputId]);

  await ClusterInputState.start(inputId);

  const deadline = Date.now() + TIMEOUT_MS;

  while (Date.now() < deadline) {
    // eslint-disable-next-line no-await-in-loop
    const nodeStates = (await fetchInputStates())[inputId] ?? {};
    const failure = failureMessage(nodeStates, failedBefore);

    if (failure) {
      throw new InputStartError(failure);
    }

    const states = Object.values(nodeStates);

    if (states.length > 0 && states.every(({ state }) => state === 'RUNNING')) {
      return;
    }

    // eslint-disable-next-line no-await-in-loop
    await wait(POLL_INTERVAL_MS);
  }

  throw new InputStartError('The input is still starting. Check its state on the Inputs page.');
};

export default startInputAndConfirm;
