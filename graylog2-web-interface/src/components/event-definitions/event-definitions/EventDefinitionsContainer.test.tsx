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

import { asMock } from 'helpers/mocking';
import useFetchEntities from 'components/common/PaginatedEntityTable/useFetchEntities';
import useUserLayoutPreferences from 'components/common/EntityDataTable/hooks/useUserLayoutPreferences';
import useScopePermissions from 'hooks/useScopePermissions';
import { layoutPreferences } from 'fixtures/entityListLayoutPreferences';
import { simpleEventDefinition } from 'fixtures/eventDefinition';

import EventDefinitionsContainer from './EventDefinitionsContainer';

jest.mock('components/common/PaginatedEntityTable/useFetchEntities');
jest.mock('components/common/EntityDataTable/hooks/useUserLayoutPreferences');
jest.mock('hooks/useScopePermissions');

const attributes = [{ id: 'title', title: 'Title', sortable: true }];

describe('EventDefinitionsContainer', () => {
  beforeEach(() => {
    asMock(useScopePermissions).mockReturnValue({
      loadingScopePermissions: false,
      scopePermissions: { is_mutable: true, is_deletable: true },
      checkPermissions: () => true,
    });
  });

  it('allows sorting by the last matched attribute from the server', async () => {
    asMock(useUserLayoutPreferences).mockReturnValue({
      data: {
        ...layoutPreferences,
        attributes: {
          title: { status: 'show' },
          matched_at: { status: 'show' },
        },
      },
      isInitialLoading: false,
      refetch: () => {},
    });
    asMock(useFetchEntities).mockReturnValue({
      data: {
        pagination: { total: 1 },
        list: [simpleEventDefinition],
        attributes: [...attributes, { id: 'matched_at', title: 'Last Matched', type: 'DATE', sortable: true }],
      },
      refetch: () => {},
      isInitialLoading: false,
    });

    render(<EventDefinitionsContainer />);

    await userEvent.click(await screen.findByRole('button', { name: /toggle last matched actions/i }));

    await screen.findByRole('menuitem', { name: /sort ascending/i });
  });
});
