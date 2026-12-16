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
import useFetchEntities from 'components/common/PaginatedEntityTable/useFetchEntities';
import { AssistantPageContextProvider, useAssistantPageSelector } from 'components/assistant';

import PaginatedEntityTable from './PaginatedEntityTable';

jest.mock('components/common/PaginatedEntityTable/useFetchEntities', () => jest.fn());
jest.mock('components/common/EntityDataTable/hooks/useUserLayoutPreferences');

type TestEntity = { id: string; title: string };

const tableLayout = {
  entityTableId: 'test-table',
  defaultSort: { attributeId: 'title', direction: 'asc' as const },
  defaultDisplayedAttributes: ['title'],
  defaultPageSize: 10,
  defaultColumnOrder: ['title'],
};

const renderTable = (props: Partial<React.ComponentProps<typeof PaginatedEntityTable<TestEntity>>> = {}) =>
  render(
    <PaginatedEntityTable<TestEntity>
      humanName="things"
      tableLayout={tableLayout}
      fetchEntities={() => Promise.resolve({ list: [], pagination: { total: 0 }, attributes: [] })}
      keyFn={(params) => ['test', params]}
      columnRenderers={{}}
      entityAttributesAreCamelCase={false}
      withoutURLParams
      {...props}
    />,
  );

const AssistantPage = () => <pre>{useAssistantPageSelector(({ page }) => JSON.stringify(page))}</pre>;

describe('PaginatedEntityTable', () => {
  it('renders an error message when fetching entities fails', async () => {
    asMock(useFetchEntities).mockReturnValue({
      isInitialLoading: false,
      refetch: jest.fn(),
      data: undefined,
      isError: true,
      error: new Error('Request failed with status 500'),
    });

    renderTable();

    await screen.findByText(/Fetching things failed/);
    await screen.findByText(/Request failed with status 500/);
  });

  it('keeps the search form visible when fetching entities fails, so filters can still be modified', async () => {
    asMock(useFetchEntities).mockReturnValue({
      isInitialLoading: false,
      refetch: jest.fn(),
      data: undefined,
      isError: true,
      error: new Error('Request failed with status 500'),
    });

    renderTable();

    await screen.findByPlaceholderText('Search for things');
  });

  it('renders the table when fetching entities succeeds', async () => {
    asMock(useFetchEntities).mockReturnValue({
      isInitialLoading: false,
      refetch: jest.fn(),
      data: {
        list: [],
        pagination: { total: 0 },
        attributes: [],
      },
      isError: false,
      error: undefined,
    });

    renderTable();

    await screen.findByText(/No things have been found/);
  });

  describe('pagination', () => {
    beforeEach(() => {
      asMock(useFetchEntities).mockReturnValue({
        isInitialLoading: false,
        refetch: jest.fn(),
        data: {
          list: [{ id: 'thing-1', title: 'Thing 1' }],
          pagination: { total: 120 },
          attributes: [],
        },
        isError: false,
        error: undefined,
      });
    });

    it('renders the regular pagination by default', async () => {
      renderTable();

      await screen.findByTestId('graylog-pagination');

      expect(screen.queryByTestId('graylog-compact-pagination')).not.toBeInTheDocument();
    });

    it('renders the compact pagination in compact view', async () => {
      renderTable({ compactView: true });

      await screen.findByTestId('graylog-compact-pagination');

      expect(screen.queryByTestId('graylog-pagination')).not.toBeInTheDocument();
    });
  });

  describe('assistant page context', () => {
    beforeEach(() => {
      asMock(useFetchEntities).mockReturnValue({
        isInitialLoading: false,
        refetch: jest.fn(),
        data: {
          list: [{ id: 'thing-1', title: 'Thing 1' }],
          pagination: { total: 120 },
          attributes: [],
        },
        isError: false,
        error: undefined,
      });
    });

    const renderWithAssistant = (props: Partial<React.ComponentProps<typeof PaginatedEntityTable<TestEntity>>>) =>
      render(
        <AssistantPageContextProvider>
          <PaginatedEntityTable<TestEntity>
            humanName="things"
            tableLayout={tableLayout}
            fetchEntities={() => Promise.resolve({ list: [], pagination: { total: 0 }, attributes: [] })}
            keyFn={(params) => ['test', params]}
            columnRenderers={{}}
            entityAttributesAreCamelCase={false}
            {...props}
          />
          <AssistantPage />
        </AssistantPageContextProvider>,
      );

    it('tells the Assistant which entities the list shows', async () => {
      renderWithAssistant({});

      await screen.findByText(
        JSON.stringify({
          type: 'entity_list',
          entity_type: 'test-table',
          total: 120,
          shown: [{ id: 'thing-1', title: 'Thing 1' }],
        }),
      );
    });

    it('leaves the page context alone for a list with local state, e.g. in a modal', async () => {
      renderWithAssistant({ withoutURLParams: true });

      await screen.findByTestId('graylog-pagination');

      expect(screen.getByText(JSON.stringify({ type: 'generic' }))).toBeInTheDocument();
    });
  });
});
