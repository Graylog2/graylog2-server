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
import { useQuery } from '@tanstack/react-query';

import type { SearchJobResult } from 'views/logic/SearchResult';

// Loaded at runtime, importing this large JSON file makes type checking slow.
import sampleSearchResultUrl from './sample-dashboards/overview_results.json?url';

const fetchSampleSearchResult = async (): Promise<Partial<SearchJobResult>> => {
  const response = await fetch(sampleSearchResultUrl);

  if (!response.ok) {
    throw new Error(`Loading sample search result failed with status ${response.status}`);
  }

  return response.json();
};

const useSampleSearchResult = (): { data: Partial<SearchJobResult> | undefined; isLoading: boolean } => {
  const { data, isLoading } = useQuery({
    queryKey: ['datanode', 'cluster-management', 'sample-search-result'],
    queryFn: fetchSampleSearchResult,
    staleTime: Infinity,
  });

  return { data, isLoading };
};

export default useSampleSearchResult;
