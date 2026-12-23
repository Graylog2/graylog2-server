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
import type { Scheduler } from '../event-definitions-types';

type HeldBackReason = {
  label: string;
  description: string;
};

// Only Novelty Detection holds definitions back so far, so the descriptions use its terms.
const HELD_BACK_REASONS: Record<string, HeldBackReason> = {
  not_enough_data: {
    label: 'Not enough data',
    description:
      'Starts once one of its streams holds data for the whole history window. An index counts only once it rotates. If this does not change, rotate the active write index of their index sets, raise their retention, or shorten the history window.',
  },
};

// A trigger in status error keeps the data of its last run, so its reason may be stale.
const getHeldBackReason = (schedulerState: Scheduler | undefined): HeldBackReason | undefined => {
  const reason = schedulerState?.data?.held_back;

  if (!reason || schedulerState.status === 'error') {
    return undefined;
  }

  return HELD_BACK_REASONS[reason] ?? { label: 'Held back', description: `Does not run yet: ${reason}.` };
};

export default getHeldBackReason;
