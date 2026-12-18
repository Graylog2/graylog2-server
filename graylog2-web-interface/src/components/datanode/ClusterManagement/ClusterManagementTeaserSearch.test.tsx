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

import type { SearchJobResult } from 'views/logic/SearchResult';

import ClusterManagementTeaserSearch from './ClusterManagementTeaserSearch';

jest.mock('components/security/teaser/TeaserSearch', () => ({
  __esModule: true,
  default: ({ searchJobResult }: { searchJobResult: Partial<SearchJobResult> }) => (
    <span>Teaser for {searchJobResult.id}</span>
  ),
}));

describe('ClusterManagementTeaserSearch', () => {
  const originalFetch = window.fetch;

  afterEach(() => {
    window.fetch = originalFetch;
  });

  it('renders the teaser with the sample search result loaded at runtime', async () => {
    const fetchMock = jest.fn((_url: string) =>
      Promise.resolve({ ok: true, json: () => Promise.resolve({ id: 'sample-job' }) } as Response),
    );
    window.fetch = fetchMock;

    render(<ClusterManagementTeaserSearch />);

    await screen.findByText('Teaser for sample-job');

    expect(fetchMock).toHaveBeenCalledWith('test-file-stub');
  });
});
