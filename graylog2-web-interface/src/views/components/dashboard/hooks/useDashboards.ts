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
import { keepPreviousData, useQuery } from '@tanstack/react-query';

import { Dashboards } from '@graylog/server-api';

import View from 'views/logic/views/View';
import type { SearchParams, Attribute } from 'stores/PaginationTypes';
import { defaultOnError } from 'util/conditional/onError';
import FiltersForQueryParams from 'components/common/EntityFilters/FiltersForQueryParams';
import type { SearchParamsForDashboards } from 'views/components/dashboard/SearchParamsForDashboards';

const INITIAL_DATA = {
  pagination: { total: 0 },
  list: [],
  attributes: [],
};

export const KEY_PREFIX = ['dashboards', 'overview'];
export const keyFn = (searchParams: SearchParams) => [...KEY_PREFIX, searchParams];

type Options = {
  enabled?: boolean;
};

export const fetchDashboards = (searchParams: SearchParamsForDashboards) =>
  Dashboards.views(
    searchParams.sort.attributeId as Parameters<typeof Dashboards.views>[0],
    searchParams.scope,
    searchParams.page,
    searchParams.pageSize,
    searchParams.sort.direction,
    searchParams.query || undefined,
    FiltersForQueryParams(searchParams.filters),
  ).then(({ elements, pagination: { total, count, page, per_page: perPage }, attributes }) => ({
    list: elements.map((item) => View.fromJSON(item)),
    pagination: { total, count, page, perPage },
    attributes,
  }));

const useDashboards = (
  searchParams: SearchParamsForDashboards,
  { enabled }: Options = { enabled: true },
): {
  data: {
    list: Readonly<Array<View>>;
    pagination: { total: number };
    attributes: Array<Attribute>;
  };
  refetch: () => void;
  isInitialLoading: boolean;
} => {
  const { data, refetch, isInitialLoading } = useQuery({
    queryKey: keyFn(searchParams),

    queryFn: () =>
      defaultOnError(
        fetchDashboards(searchParams),
        'Loading dashboards failed with status',
        'Could not load dashboards',
      ),
    placeholderData: keepPreviousData,
    enabled,
  });

  return {
    data: data ?? INITIAL_DATA,
    refetch,
    isInitialLoading,
  };
};

export default useDashboards;
