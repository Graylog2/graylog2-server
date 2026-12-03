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
import type { PluginExports } from 'graylog-web-plugin/plugin';
import { PluginStore } from 'graylog-web-plugin/plugin';

import LinkToNode from 'components/common/LinkToNode';
import StreamTitle from 'components/common/markdown/StreamTitle';

type EntityLinkResolver = NonNullable<PluginExports['markdown.entityLinkResolvers']>[number];
type Title = Extract<ReturnType<EntityLinkResolver['resolve']>, { grnType: string }>['Title'];
type LinkProps = React.ComponentProps<Extract<ReturnType<EntityLinkResolver['resolve']>, { Link: unknown }>['Link']>;

const OBJECT_ID = /^[0-9a-f]{24}$/i;

// E.g. the Security dashboards, whose ids are not ObjectIds.
const hasPluginRoute = (id: string, grnType: string) =>
  (PluginStore.exports('entityRoutes') ?? []).some((resolver) => !!resolver(id, grnType));

// Links only ids of the entity's format or with a page of a plugin, so a shortened or made-up id is shown as text
// instead of a broken link.
const pageLink = (uriSegment: string, grnType: string, idFormat: RegExp, Title?: Title): EntityLinkResolver => ({
  uriSegment,
  resolve: ([id]) =>
    id && (idFormat.test(id) || hasPluginRoute(id, grnType)) ? { grnType, id, ...(Title ? { Title } : {}) } : null,
});

const NodeLink = ({ id, children = undefined }: LinkProps) => <LinkToNode nodeId={id}>{children}</LinkToNode>;

const entityLinkResolvers: PluginExports['markdown.entityLinkResolvers'] = [
  pageLink('streams', 'stream', OBJECT_ID, StreamTitle),
  pageLink('dashboards', 'dashboard', OBJECT_ID),
  pageLink('searches', 'search', OBJECT_ID),
  pageLink('event-notifications', 'notification', OBJECT_ID),
  pageLink('index-sets', 'index_set', OBJECT_ID),
  pageLink('inputs', 'input', OBJECT_ID),
  pageLink('pipelines', 'pipeline', OBJECT_ID),
  pageLink('pipeline-rules', 'pipeline_rule', OBJECT_ID),
  // Node ids can be set in the node id file, so there is no format to check: the link checks the cluster's nodes.
  { uriSegment: 'nodes', resolve: ([id]) => (id ? { id, Link: NodeLink } : null) },
];

export default entityLinkResolvers;
