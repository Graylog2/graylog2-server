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
import { render, screen, waitFor } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import { EventsDefinitions } from '@graylog/server-api';

import { asMock } from 'helpers/mocking';
import useSelectedEntities from 'components/common/EntityDataTable/hooks/useSelectedEntities';
import UserNotification from 'util/UserNotification';

import BulkActions from './BulkActions';

jest.mock('components/common/EntityDataTable/hooks/useSelectedEntities');
jest.mock('util/UserNotification', () => ({ success: jest.fn(), error: jest.fn() }));
jest.mock('@graylog/server-api', () => ({
  EventsDefinitions: {
    bulkSchedule: jest.fn(),
    bulkUnschedule: jest.fn(),
    bulkDelete: jest.fn(),
  },
}));

const CAP_MESSAGE = 'At most 2 Novelty Detection definitions can be enabled at the same time.';
const STREAMS_MESSAGE = 'At least one stream or stream category is required.';

const enableSelected = async () => {
  render(<BulkActions />);

  await userEvent.click(await screen.findByRole('button', { name: /bulk actions/i }));
  await userEvent.click(await screen.findByRole('menuitem', { name: 'Enable' }));
  await userEvent.click(await screen.findByRole('button', { name: /confirm/i }));

  await waitFor(() => expect(UserNotification.error).toHaveBeenCalled());
};

describe('Event definitions BulkActions', () => {
  beforeEach(() => {
    asMock(useSelectedEntities).mockReturnValue({
      selectedEntities: ['def-1', 'def-2', 'def-3'],
      setSelectedEntities: () => {},
      selectEntity: () => {},
      deselectEntity: () => {},
      toggleEntitySelect: () => {},
      isSomeRowsSelected: true,
      isAllRowsSelected: false,
    });
  });

  it('lists a shared failure explanation once after the count line', async () => {
    asMock(EventsDefinitions.bulkSchedule).mockResolvedValue({
      successfully_performed: 1,
      errors: [],
      failures: [
        { entity_id: 'def-2', failure_explanation: CAP_MESSAGE },
        { entity_id: 'def-3', failure_explanation: CAP_MESSAGE },
      ],
    });

    await enableSelected();

    expect(UserNotification.error).toHaveBeenCalledWith(
      `2 out of 3 selected event definitions could not be enabled. ${CAP_MESSAGE}`,
    );
  });

  it('lists at most three distinct failure explanations and counts the rest', async () => {
    asMock(useSelectedEntities).mockReturnValue({
      selectedEntities: ['def-1', 'def-2', 'def-3', 'def-4', 'def-5'],
      setSelectedEntities: () => {},
      selectEntity: () => {},
      deselectEntity: () => {},
      toggleEntitySelect: () => {},
      isSomeRowsSelected: true,
      isAllRowsSelected: false,
    });
    asMock(EventsDefinitions.bulkSchedule).mockResolvedValue({
      successfully_performed: 0,
      errors: [],
      failures: [
        { entity_id: 'def-1', failure_explanation: 'Reason 1.' },
        { entity_id: 'def-2', failure_explanation: 'Reason 2.' },
        { entity_id: 'def-3', failure_explanation: 'Reason 3.' },
        { entity_id: 'def-4', failure_explanation: 'Reason 4.' },
        { entity_id: 'def-5', failure_explanation: 'Reason 5.' },
      ],
    });

    await enableSelected();

    expect(UserNotification.error).toHaveBeenCalledWith(
      '5 out of 5 selected event definitions could not be enabled. Reason 1. Reason 2. Reason 3. And 2 more reasons.',
    );
  });

  it('lists every distinct failure explanation', async () => {
    asMock(EventsDefinitions.bulkSchedule).mockResolvedValue({
      successfully_performed: 1,
      errors: [],
      failures: [
        { entity_id: 'def-2', failure_explanation: CAP_MESSAGE },
        { entity_id: 'def-3', failure_explanation: STREAMS_MESSAGE },
      ],
    });

    await enableSelected();

    expect(UserNotification.error).toHaveBeenCalledWith(
      `2 out of 3 selected event definitions could not be enabled. ${CAP_MESSAGE} ${STREAMS_MESSAGE}`,
    );
  });
});
