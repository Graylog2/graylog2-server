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
import { render, screen } from 'wrappedTestingLibrary';

import asMock from 'helpers/mocking/AsMock';
import useEventById from 'hooks/useEventById';
import useEventsAdditionalData from 'components/events/ReplaySearchSidebar/hooks/useEventsAdditionalData';

import GeneralEventSideBar from './GeneralEventSideBar';

jest.mock('hooks/useEventById');
jest.mock('components/events/ReplaySearchSidebar/hooks/useEventsAdditionalData');

describe('GeneralEventSideBar', () => {
  beforeEach(() => {
    asMock(useEventsAdditionalData).mockReturnValue({
      meta: null,
      canReadEventDefinition: false,
      isLoadingEventDefinition: false,
      eventDefinitionEventProcedureId: '',
    });
  });

  it('shows an error for an event which cannot be loaded', async () => {
    asMock(useEventById).mockReturnValue({
      data: undefined,
      refetch: jest.fn(),
      isLoading: false,
      isFetched: true,
    });

    render(<GeneralEventSideBar alertId="01J9Z3K5V6W7X8Y9Z0A1B2C3D4" />);

    await screen.findByText('The event or alert could not be loaded.');

    expect(screen.queryByText('Event Details')).not.toBeInTheDocument();
  });
});
