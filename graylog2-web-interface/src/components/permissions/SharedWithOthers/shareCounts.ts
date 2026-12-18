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
import type { AuthorizationShares } from '@graylog/server-api';

import { CAPABILITY_TITLES } from 'logic/permissions/Capability';
import StringUtils from 'util/StringUtils';
import type { StubResponse } from 'util/UtilityTypes';

export type ShareSummary = StubResponse<typeof AuthorizationShares.getSummaries>['summaries'][string];
export type GranteeShare = StubResponse<typeof AuthorizationShares.getGrantees>['grantees'][number];
type Capability = GranteeShare['capability'];

const CAPABILITY_ORDER: Array<Capability> = ['own', 'manage', 'view'];

/**
 * Formats the grantee counts of an entity per access level, e.g. "1 Owner, 3 Viewers". Leaves out levels without grantees.
 */
export const formatShareCounts = (summary: ShareSummary) =>
  CAPABILITY_ORDER.filter((capability) => summary[capability] > 0)
    .map((capability) => {
      const title = CAPABILITY_TITLES[capability];

      return `${summary[capability]} ${StringUtils.pluralize(summary[capability], title, `${title}s`)}`;
    })
    .join(', ');

/**
 * Sorts grantees by access level (Owner, Manager, Viewer), then by name.
 */
export const sortGranteeShares = (shares: Array<GranteeShare>) =>
  [...shares].sort(
    (a, b) =>
      CAPABILITY_ORDER.indexOf(a.capability) - CAPABILITY_ORDER.indexOf(b.capability) ||
      a.grantee.title.localeCompare(b.grantee.title),
  );
