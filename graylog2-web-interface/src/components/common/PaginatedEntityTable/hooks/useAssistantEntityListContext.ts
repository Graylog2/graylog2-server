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
import { useMemo } from 'react';

import { useAssistantPageContext } from 'components/assistant';
import type { EntityListPage } from 'components/assistant';
import type { EntityBase } from 'components/common/EntityDataTable/types';
import type { SearchParams } from 'stores/PaginationTypes';

const MAX_SHOWN_ENTITIES = 50;

const entityTitle = (entity: EntityBase) => {
  const { title, name } = entity as EntityBase & { title?: unknown; name?: unknown };

  if (typeof title === 'string') {
    return title;
  }

  return typeof name === 'string' ? name : undefined;
};

export const entityListPage = (
  entityType: string,
  searchParams: SearchParams,
  entities: Array<EntityBase>,
  total: number,
): EntityListPage => ({
  type: 'entity_list',
  entity_type: entityType,
  query: searchParams.query?.trim() ? searchParams.query : undefined,
  filters: searchParams.filters?.isEmpty()
    ? undefined
    : searchParams.filters
        ?.entrySeq()
        .toArray()
        .flatMap(([attribute, values]) => values.map((value) => `${attribute}=${value}`)),
  total,
  shown: entities.slice(0, MAX_SHOWN_ENTITIES).map((entity) => ({ id: entity.id, title: entityTitle(entity) })),
});

// Tells the Assistant which entities the list shows, while it is the page's main list.
const useAssistantEntityListContext = (
  enabled: boolean,
  entityType: string,
  searchParams: SearchParams,
  entities: Array<EntityBase> | undefined,
  total: number,
) =>
  useAssistantPageContext(
    useMemo(
      () => (enabled && entities ? entityListPage(entityType, searchParams, entities, total) : undefined),
      [enabled, entities, entityType, searchParams, total],
    ),
  );

export default useAssistantEntityListContext;
