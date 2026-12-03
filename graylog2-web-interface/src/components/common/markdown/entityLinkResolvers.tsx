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

import LinkToNode from 'components/common/LinkToNode';
import pageLink from 'components/common/markdown/pageLink';
import StreamTitle from 'components/common/markdown/StreamTitle';

type EntityLinkResolver = NonNullable<PluginExports['markdown.entityLinkResolvers']>[number];
type LinkProps = React.ComponentProps<Extract<ReturnType<EntityLinkResolver['resolve']>, { Link: unknown }>['Link']>;

const NodeLink = ({ id, children = undefined }: LinkProps) => <LinkToNode nodeId={id}>{children}</LinkToNode>;

const entityLinkResolvers: PluginExports['markdown.entityLinkResolvers'] = [
  pageLink('streams', 'stream', StreamTitle),
  pageLink('dashboards', 'dashboard'),
  pageLink('searches', 'search'),
  pageLink('event-notifications', 'notification'),
  pageLink('index-sets', 'index_set'),
  pageLink('inputs', 'input'),
  pageLink('pipelines', 'pipeline'),
  pageLink('pipeline-rules', 'pipeline_rule'),
  // Node ids can be set in the node id file, so there is no format to check: the link checks the cluster's nodes.
  { uriSegment: 'nodes', resolve: ([id]) => (id ? { id, Link: NodeLink } : null) },
];

export default entityLinkResolvers;
