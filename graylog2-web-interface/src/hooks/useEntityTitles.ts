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
import { create, windowScheduler } from '@yornaath/batshit';
import uniqBy from 'lodash/uniqBy';

import { SystemCatalog } from '@graylog/server-api';

import { defaultOnError } from 'util/conditional/onError';
import type { RequestOptions } from 'routing/request';

export type EntityRef = { id: string; type: string };

const fetchEntityTitles = (entities: Array<EntityRef>, requestOptions?: RequestOptions) =>
  SystemCatalog.getTitles({ entities: entities as any }, requestOptions);

type TitlesResponse = Awaited<ReturnType<typeof fetchEntityTitles>>;

// Batches the requests of components rendered together, e.g. the cells of a table page.
// Handles errors per batch, so a failed request shows one notification instead of one per component.
const createEntityTitlesBatcher = (requestOptions?: RequestOptions) =>
  create({
    fetcher: (entities: Array<EntityRef>) =>
      defaultOnError(
        fetchEntityTitles(
          uniqBy(entities, ({ id, type }) => `${type}:${id}`),
          requestOptions,
        ),
        'Loading entity titles failed with status',
        'Could not load entity titles',
      ),
    resolver: (response: TitlesResponse, { id }: EntityRef) => ({
      id,
      title: response.entities?.find((entity) => entity.id === id)?.title,
      isPermitted: !response.not_permitted_to_view?.includes(id),
    }),
    scheduler: windowScheduler(10),
  });

const entityTitles = createEntityTitlesBatcher();
const backgroundEntityTitles = createEntityTitlesBatcher({ requestShouldExtendSession: false });

const useEntityTitles = (
  entities: Array<EntityRef>,
  { requestShouldExtendSession = true }: { requestShouldExtendSession?: boolean } = {},
): {
  titlesById: Record<string, string>;
  notPermittedIds: Set<string>;
  isInitialLoading: boolean;
  isFetching: boolean;
  isError: boolean;
} => {
  const stableEntities = [...entities].sort((a, b) => a.id.localeCompare(b.id));
  const enabled = stableEntities.length > 0;

  const { data, isInitialLoading, isFetching, isError } = useQuery({
    queryKey: ['entity_titles', stableEntities, { requestShouldExtendSession }],
    queryFn: () => {
      const batcher = requestShouldExtendSession ? entityTitles : backgroundEntityTitles;

      return Promise.all(stableEntities.map((entity) => batcher.fetch(entity)));
    },
    enabled,
    placeholderData: keepPreviousData,
  });

  const titlesById: Record<string, string> = Object.fromEntries(
    (data ?? []).filter(({ title }) => title !== undefined).map(({ id, title }) => [id, title]),
  );
  const notPermittedIds = new Set((data ?? []).filter(({ isPermitted }) => !isPermitted).map(({ id }) => id));

  return {
    titlesById,
    notPermittedIds,
    isInitialLoading,
    isFetching,
    isError,
  };
};

export default useEntityTitles;
