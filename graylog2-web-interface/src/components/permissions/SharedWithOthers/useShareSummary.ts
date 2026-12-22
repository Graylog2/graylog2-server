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
import { create, indexedResolver, windowScheduler } from '@yornaath/batshit';

import { AuthorizationShares } from '@graylog/server-api';

import { entityShareDetailsQueryKey } from 'hooks/useEntityShareState';
import { defaultOnError } from 'util/conditional/onError';

import type { ShareSummary } from './shareCounts';

const shareSummaries = create({
  fetcher: (grns: Array<string>) =>
    defaultOnError(
      AuthorizationShares.getSummaries({ grns }),
      'Loading sharing information failed with status',
      'Could not load sharing information',
    ).then(({ summaries }) => summaries),
  resolver: indexedResolver(),
  scheduler: windowScheduler(10),
});

const useShareSummary = (
  grn: string,
): {
  data: ShareSummary | null | undefined;
  isInitialLoading: boolean;
  isError: boolean;
} => {
  const { data, isInitialLoading, isError } = useQuery({
    queryKey: [...entityShareDetailsQueryKey(grn), 'summary'],
    // An entity without counted grantees is not part of the response.
    queryFn: () => shareSummaries.fetch(grn).then((summary) => summary ?? null),
    retry: false,
  });

  return { data, isInitialLoading, isError };
};

export default useShareSummary;
