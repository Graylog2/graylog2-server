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

import { asMock, MockStore } from 'helpers/mocking';
import useParams from 'routing/useParams';
import fetch from 'logic/rest/FetchProvider';
import universalSearch from 'stores/search/UniversalSearch';

import EditExtractorsPage from './EditExtractorsPage';

jest.mock('logic/rest/FetchProvider', () => jest.fn(() => Promise.resolve()));
jest.mock('stores/sessions/SessionStore', () => ({ SessionStore: MockStore(['isLoggedIn', jest.fn()]) }));
jest.mock('stores/system/SystemStore', () => ({ SystemStore: MockStore() }));
jest.mock('routing/useParams');
jest.mock('stores/search/UniversalSearch', () => jest.fn());

jest.mock('@graylog/server-api', () => ({
  SystemGrok: { listGrokPatterns: jest.fn(() => Promise.resolve({ patterns: [] })) },
}));

const storedExtractor = (id: string) => ({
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
});

const openEditor = (extractorId: string) => {
  asMock(useParams).mockReturnValue({ inputId: 'input-1', extractorId });

  return render(<EditExtractorsPage />);
};

const findEditorFor = (extractorId: string) =>
  screen.findByRole('heading', { name: new RegExp(`edit extractor extractor ${extractorId}`, 'i') });

const findTitleField = () => screen.findByLabelText(/extractor title/i);

describe('EditExtractorsPage', () => {
  beforeEach(() => {
    asMock(universalSearch).mockResolvedValue({ total_results: 0, messages: [] } as Awaited<
      ReturnType<typeof universalSearch>
    >);

    asMock(fetch).mockImplementation((_method: string, url: string) => {
      const extractorId = url.match(/\/extractors\/(\w+)$/)?.[1];

      return Promise.resolve(
        extractorId ? storedExtractor(extractorId) : { id: 'input-1', title: 'Input', global: true },
      );
    });
  });

  it('shows and saves the selected extractor after another one was edited', async () => {
    const { unmount } = openEditor('A');

    expect(await findTitleField()).toHaveValue('Extractor A');

    unmount();
    openEditor('B');
    await findEditorFor('B');

    expect(await findTitleField()).toHaveValue('Extractor B');

    await userEvent.click(await screen.findByRole('button', { name: /update extractor/i }));

    await waitFor(() =>
      expect(fetch).toHaveBeenCalledWith(
        'PUT',
        expect.stringMatching(/\/extractors\/B$/),
        expect.objectContaining({ title: 'Extractor B' }),
      ),
    );
  });

  it('discards unsaved changes when reopening an extractor', async () => {
    const { unmount } = openEditor('A');

    await findEditorFor('A');
    await userEvent.type(await findTitleField(), ' unsaved');
    unmount();
    openEditor('A');
    await findEditorFor('A');

    expect(await findTitleField()).toHaveValue('Extractor A');
  });
});
