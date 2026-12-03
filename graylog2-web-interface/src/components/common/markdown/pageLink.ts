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
import type { PluginExports } from 'graylog-web-plugin/plugin';
import { PluginStore } from 'graylog-web-plugin/plugin';

import { getFirstMatchingEntityRouteFromPlugin } from 'routing/hooks/useShowRouteForEntity';

type EntityLinkResolver = NonNullable<PluginExports['markdown.entityLinkResolvers']>[number];
type Title = Extract<ReturnType<EntityLinkResolver['resolve']>, { grnType: string }>['Title'];

const OBJECT_ID = /^[0-9a-f]{24}$/i;

export const isObjectId = (value: string | undefined): value is string => !!value && OBJECT_ID.test(value);

// E.g. the Security dashboards, whose ids are not ObjectIds. Resolvers run outside of React, hence no hook.
const hasPluginRoute = (id: string, grnType: string) =>
  !!getFirstMatchingEntityRouteFromPlugin(PluginStore.exports('entityRoutes'), id, grnType);

// Links only ObjectIds and ids a plugin has a page for, so a shortened or made-up id is shown as text instead of a
// broken link.
const pageLink = (uriSegment: string, grnType: string, Title?: Title): EntityLinkResolver => ({
  uriSegment,
  resolve: ([id]) =>
    isObjectId(id) || (id && hasPluginRoute(id, grnType)) ? { grnType, id, ...(Title ? { Title } : {}) } : null,
});

export default pageLink;
