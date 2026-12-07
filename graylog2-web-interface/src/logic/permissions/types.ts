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
import type * as Immutable from 'immutable';

import type { AuthorizationShares } from '@graylog/server-api';

import type { StubResponse } from 'util/UtilityTypes';
import type SharedEntity from 'logic/permissions/SharedEntity';

export type GRN = string;

export type GRNType =
  | 'user'
  | 'team'
  | 'dashboard'
  | 'event_definition'
  | 'notification'
  | 'search'
  | 'stream'
  | 'global'
  | 'search_filter';

export type EntityShareResponse = StubResponse<typeof AuthorizationShares.prepareShare>;

export type CapabilityType = EntityShareResponse['available_capabilities'][number];

export type GranteeType = EntityShareResponse['available_grantees'][number];

export type ActiveShareType = {
  grant: GRN;
  grantee: GRN;
  capability: GRN;
};

export type SharedEntityType = {
  id: GRN;
  owners: Array<GranteeType>;
  title: string;
  type: string;
};

export type SharedEntities = Immutable.List<SharedEntity>;
