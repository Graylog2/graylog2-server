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
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';

import { Extractors } from '@graylog/server-api';

import { asMock } from 'helpers/mocking';
import useParams from 'routing/useParams';
import { fetchInput } from 'hooks/useInputs';
import universalSearch from 'stores/search/UniversalSearch';
import defaultQueryOptions from 'contexts/defaultQueryOptions';

import EditExtractorsPage from './EditExtractorsPage';

jest.mock('routing/useParams');
jest.mock('hooks/useInputs', () => ({ fetchInput: jest.fn() }));
jest.mock('stores/search/UniversalSearch', () => jest.fn());
jest.mock('@graylog/server-api', () => ({
  Extractors: { single: jest.fn() },
  SystemGrok: { listGrokPatterns: jest.fn(() => Promise.resolve({ patterns: [] })) },
}));

type StoredExtractor = Awaited<ReturnType<typeof Extractors.single>>;

const storedExtractor = (id: string) =>
  ({
    id,
    title: `Extractor ${id}`,
    type: 'grok',
    source_field: 'message',
    target_field: '',
    condition_type: 'none',
    condition_value: '',
    cursor_strategy: 'copy',
    converters: [],
    extractor_config: { grok_pattern: `%{PATTERN_${id}}` },
    order: 0,
  }) as unknown as StoredExtractor;

const findTitleField = () => screen.findByLabelText(/extractor title/i);

describe('EditExtractorsPage', () => {
  let queryClient: QueryClient;

  const openEditor = (extractorId: string) => {
    asMock(useParams).mockReturnValue({ inputId: 'input-1', extractorId });

    const { unmount } = render(
      <QueryClientProvider client={queryClient}>
        <EditExtractorsPage />
      </QueryClientProvider>,
    );

    return async () => {
      unmount();

      await waitFor(() => expect(queryClient.isFetching()).toBe(0));
      await new Promise((resolve) => {
        setTimeout(resolve, 0);
      });
    };
  };

  beforeEach(() => {
    queryClient = new QueryClient({ defaultOptions: { queries: { ...defaultQueryOptions, retry: false } } });

    asMock(fetchInput).mockResolvedValue({ id: 'input-1', title: 'Input', global: true } as Awaited<
      ReturnType<typeof fetchInput>
    >);

    asMock(universalSearch).mockResolvedValue({ total_results: 0, messages: [] } as Awaited<
      ReturnType<typeof universalSearch>
    >);

    asMock(Extractors.single).mockImplementation((_inputId, extractorId) =>
      Promise.resolve(storedExtractor(extractorId)),
    );
  });

  it('shows the selected extractor after another one was edited', async () => {
    const leaveEditor = openEditor('A');

    expect(await findTitleField()).toHaveValue('Extractor A');

    await leaveEditor();
    openEditor('B');

    expect(await findTitleField()).toHaveValue('Extractor B');
  });

  it('discards unsaved changes when reopening an extractor', async () => {
    const leaveEditor = openEditor('A');

    await userEvent.type(await findTitleField(), ' unsaved');
    await leaveEditor();
    openEditor('A');

    expect(await findTitleField()).toHaveValue('Extractor A');
  });

  it('shows the stored extractor when it changed since it was last opened', async () => {
    const leaveEditor = openEditor('A');

    await findTitleField();
    await leaveEditor();

    asMock(Extractors.single).mockResolvedValue({ ...storedExtractor('A'), title: 'Renamed' });

    openEditor('A');

    expect(await findTitleField()).toHaveValue('Renamed');
  });
});
