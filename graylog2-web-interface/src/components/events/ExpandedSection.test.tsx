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
import userEvent from '@testing-library/user-event';

import MetaDataContext from 'components/common/EntityDataTable/contexts/MetaDataContext';
import { eventsTableElements } from 'components/events/Constants';
import { events as eventsFixtures } from 'fixtures/events';
import { useTableFetchContext } from 'components/common/PaginatedEntityTable';
import useUserLayoutPreferences from 'components/common/EntityDataTable/hooks/useUserLayoutPreferences';
import useExpandedSections from 'components/common/EntityDataTable/hooks/useExpandedSections';
import { asMock } from 'helpers/mocking';
import type { Attribute } from 'stores/PaginationTypes';
import type { Event } from 'components/events/events/types';

import ExpandedSection from './ExpandedSection';

jest.mock('components/common/EntityDataTable/hooks/useUserLayoutPreferences', () =>
  jest.fn(() => ({ data: {}, isInitialLoading: false })),
);
jest.mock('components/common/EntityDataTable/hooks/useExpandedSections');
jest.mock('components/common/PaginatedEntityTable', () => ({
  useTableFetchContext: jest.fn(),
}));
jest.mock('components/event-definitions/hooks/useEventDefinitions', () => ({
  useEventDefinitionWithContext: () => ({
    data: { eventDefinition: { event_procedure: '' } },
    isFetching: false,
  }),
}));

describe('ExpandedSection', () => {
  const attributes: Attribute[] = [
    { id: 'id', title: 'ID' },
    { id: 'fields', title: 'Additional Fields' },
  ];

  asMock(useTableFetchContext).mockReturnValue({
    refetch: jest.fn(),
    attributes,
    entityTableId: eventsTableElements.defaultLayout.entityTableId,
  });

  const baseEvent = { ...eventsFixtures[0], fields: { field: 'The Additional Field' } } as unknown as Event;

  const renderSUT = () =>
    render(
      <MetaDataContext.Provider value={{ meta: {} }}>
        <ExpandedSection event={baseEvent} />
      </MetaDataContext.Provider>,
    );

  it('renders event attributes provided by table fetch context', async () => {
    renderSUT();

    await screen.findByText(baseEvent.id);
    await screen.findByText('The Additional Field');
  });

  it('also renders attributes which are displayed as table columns', async () => {
    asMock(useUserLayoutPreferences).mockReturnValue({
      data: { attributes: { fields: { status: 'show' } } },
      isInitialLoading: false,
      refetch: jest.fn(),
    });

    renderSUT();

    await screen.findByText('The Additional Field');
  });

  it('does not toggle the details when clicking the message in them', async () => {
    const toggleSection = jest.fn();
    asMock(useExpandedSections).mockReturnValue({ toggleSection, collapseSection: jest.fn(), expandedSections: {} });
    asMock(useTableFetchContext).mockReturnValue({
      refetch: jest.fn(),
      attributes: [{ id: 'message', title: 'Message' }],
      entityTableId: eventsTableElements.defaultLayout.entityTableId,
    });

    render(
      <MetaDataContext.Provider value={{ meta: {} }}>
        <ExpandedSection event={{ ...baseEvent, message: 'The event message' }} />
      </MetaDataContext.Provider>,
    );

    await userEvent.click(await screen.findByText('The event message'));

    expect(toggleSection).not.toHaveBeenCalled();
  });
});
