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
import { render, screen, within } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import { asMock } from 'helpers/mocking';
import useFetchEntities from 'components/common/PaginatedEntityTable/useFetchEntities';
import useUserLayoutPreferences from 'components/common/EntityDataTable/hooks/useUserLayoutPreferences';
import useShareSummary from 'components/permissions/SharedWithOthers/useShareSummary';
import useEntityGrantees from 'components/permissions/SharedWithOthers/useEntityGrantees';
import type { EventNotification } from 'components/event-notifications/hooks/useEventNotifications';
import { jane } from 'fixtures/entityShareState';

import EventNotificationsContainer from './EventNotificationsContainer';

jest.mock('components/common/PaginatedEntityTable/useFetchEntities');
jest.mock('components/common/EntityDataTable/hooks/useUserLayoutPreferences');
jest.mock('components/permissions/SharedWithOthers/useShareSummary');
jest.mock('components/permissions/SharedWithOthers/useEntityGrantees');

const notification: EventNotification = {
  id: 'notification-id',
  title: 'Email Notification',
  description: '',
  config: { type: 'email-notification-v1' },
};

describe('EventNotificationsContainer', () => {
  beforeEach(() => {
    asMock(useFetchEntities).mockReturnValue({
      data: {
        pagination: { total: 1 },
        list: [notification],
        attributes: [{ id: 'title', title: 'Title', sortable: true }],
      },
      isInitialLoading: false,
      refetch: () => {},
    });
  });

  it('hides sharing counts and the sharing section by default', async () => {
    asMock(useUserLayoutPreferences).mockReturnValue({
      data: {},
      isInitialLoading: false,
      refetch: () => {},
    });

    render(<EventNotificationsContainer />);

    const row = await screen.findByTestId(`table-row-${notification.id}`);

    expect(screen.queryByRole('columnheader', { name: /shared with others/i })).not.toBeInTheDocument();
    expect(within(row).queryByRole('button', { name: 'Expand row' })).not.toBeInTheDocument();
  });

  it('shows the count and opens the notification sharing section', async () => {
    asMock(useUserLayoutPreferences).mockReturnValue({
      data: { attributes: { title: { status: 'show' }, shared_with_others: { status: 'show' } } },
      isInitialLoading: false,
      refetch: () => {},
    });
    asMock(useShareSummary).mockReturnValue({
      data: { own: 0, manage: 0, view: 1 },
      isInitialLoading: false,
      isError: false,
    });
    asMock(useEntityGrantees).mockReturnValue({
      data: [{ grantee: jane.toJSON(), capability: 'view' }],
      isInitialLoading: false,
      isError: false,
    });

    render(<EventNotificationsContainer />);

    await screen.findByRole('columnheader', { name: /shared with others/i });
    const row = await screen.findByTestId(`table-row-${notification.id}`);
    await userEvent.click(within(row).getByRole('button', { name: /1 Viewer/ }));
    await within(row).findByText(jane.title);

    expect(useShareSummary).toHaveBeenCalledWith('grn::::notification:notification-id');
    expect(useEntityGrantees).toHaveBeenCalledWith('grn::::notification:notification-id');
  });
});
