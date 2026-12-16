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
import * as Immutable from 'immutable';
import type { Optional } from 'utility-types';

import { AuthorizationShares } from '@graylog/server-api';

import SharedEntity from 'logic/permissions/SharedEntity';
import ApiRoutes from 'routing/ApiRoutes';
import fetch from 'logic/rest/FetchProvider';
import type { EntityShareStateJson, SelectedGranteeCapabilities } from 'logic/permissions/EntityShareState';
import EntityShareState from 'logic/permissions/EntityShareState';
import type {
  EntityCreateSharePayload,
  EntitySharePayload,
  PaginatedEntityShares,
} from 'actions/permissions/EntityShareActions';
import { qualifyUrl } from 'util/URLUtils';
import type { GRN } from 'logic/permissions/types';
import PaginationURL from 'util/PaginationURL';
import type { Pagination } from 'stores/PaginationTypes';

const DEFAULT_PREPARE_PAYLOAD = {};

type CapabilityId = EntityShareStateJson['active_shares'][number]['capability'];
const CAPABILITY_IDS: Array<string> = ['view', 'manage', 'own'] satisfies Array<CapabilityId>;
const isCapabilityId = (id: string): id is CapabilityId => CAPABILITY_IDS.includes(id);

const toCapabilitiesRequest = (selectedGranteeCapabilities: SelectedGranteeCapabilities | undefined) =>
  selectedGranteeCapabilities
    ? Object.fromEntries(
        selectedGranteeCapabilities
          .entrySeq()
          .toArray()
          .filter((entry): entry is [string, CapabilityId] => isCapabilityId(entry[1])),
      )
    : undefined;

const formatPaginatedSharesResponse = ({
  additional_queries: additionalQueries,
  context,
  count,
  entities,
  page,
  per_page: perPage,
  query,
  total,
}): PaginatedEntityShares => ({
  list: Immutable.List<SharedEntity>(entities.map((se) => SharedEntity.fromJSON(se))),
  context: {
    granteeCapabilities: context.grantee_capabilities,
  },
  pagination: {
    additionalQueries,
    page,
    perPage,
    query,
    count,
    total,
  },
});

export const prepareEntityShare = (
  entityGRN: GRN,
  payload: Optional<EntitySharePayload> = DEFAULT_PREPARE_PAYLOAD,
): Promise<EntityShareState> =>
  AuthorizationShares.prepareShare(entityGRN, {
    ...payload,
    selected_grantee_capabilities: toCapabilitiesRequest(payload.selected_grantee_capabilities),
  }).then((response) => EntityShareState.fromJSON(response));

export const prepareEntityCreateShare = (
  payload: EntityCreateSharePayload = DEFAULT_PREPARE_PAYLOAD,
): Promise<EntityShareState> =>
  AuthorizationShares.prepareGenericShare({
    ...payload,
    selected_grantee_capabilities: toCapabilitiesRequest(payload.selected_grantee_capabilities),
  }).then((response) => EntityShareState.fromJSON(response));

export const updateEntityShare = (entityGRN: GRN, payload: EntitySharePayload): Promise<EntityShareState> => {
  const url = qualifyUrl(ApiRoutes.EntityShareController.update(entityGRN).url);

  return fetch('POST', url, JSON.stringify(payload)).then((response: EntityShareStateJson) =>
    EntityShareState.fromJSON(response),
  );
};

export const loadUserSharesPaginated = (userId: string, pagination: Pagination): Promise<PaginatedEntityShares> => {
  const { page, perPage, query, additionalQueries } = pagination;
  const url = PaginationURL(
    ApiRoutes.EntityShareController.userSharesPaginated(userId).url,
    page,
    perPage,
    query,
    additionalQueries,
  );

  return fetch('GET', qualifyUrl(url)).then(formatPaginatedSharesResponse);
};
