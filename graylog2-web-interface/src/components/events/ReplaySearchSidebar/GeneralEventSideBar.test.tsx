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
import type { Event } from 'components/events/events/types';

import GeneralEventSideBar from './GeneralEventSideBar';

jest.mock('hooks/useEventById');
jest.mock('components/events/ReplaySearchSidebar/hooks/useEventsAdditionalData');

const event = {
  id: '01J9Z3K5V6W7X8Y9Z0A1B2C3D4',
  event_definition_id: 'definition-id',
  message: 'Failed login for admin',
  alert: false,
} as Event;

const definitionState = (state: { canReadEventDefinition: boolean; isLoadingEventDefinition: boolean }) =>
  asMock(useEventsAdditionalData).mockReturnValue({
    meta: { context: { event_definitions: {} } },
    eventDefinitionEventProcedureId: '',
    ...state,
  });

describe('GeneralEventSideBar', () => {
  beforeEach(() => {
    definitionState({ canReadEventDefinition: false, isLoadingEventDefinition: false });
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

  it('shows the event while its event definition is loading', async () => {
    asMock(useEventById).mockReturnValue({ data: event, refetch: jest.fn(), isLoading: false, isFetched: true });
    definitionState({ canReadEventDefinition: false, isLoadingEventDefinition: true });

    render(<GeneralEventSideBar alertId={event.id} />);

    await screen.findByText('Failed login for admin');
    await screen.findByText('Loading...');
  });

  it('shows the event without an event definition the user may not read', async () => {
    asMock(useEventById).mockReturnValue({ data: event, refetch: jest.fn(), isLoading: false, isFetched: true });

    render(<GeneralEventSideBar alertId={event.id} />);

    await screen.findByText('Failed login for admin');

    expect(screen.queryByText('Event Definition Details')).not.toBeInTheDocument();
  });

  it('shows an error for an event definition which cannot be loaded', async () => {
    asMock(useEventById).mockReturnValue({ data: undefined, refetch: jest.fn(), isLoading: false, isFetched: false });

    render(<GeneralEventSideBar alertId={undefined} definitionId="definition-id" />);

    await screen.findByText('The event definition could not be loaded.');
  });
});
