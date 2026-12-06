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
import type { EntityLinkResolver, EntityLinkTitleProps } from 'graylog-web-plugin/plugin';

import LinkToNode from 'components/common/LinkToNode';
import EventDefinitionLink from 'components/common/markdown/EventDefinitionLink';
import pageLink, { isObjectId } from 'components/common/markdown/pageLink';
import StreamTitle from 'components/common/markdown/StreamTitle';
import SidebarEventDetails from 'components/events/SidebarEventDetails';

// Event ids are ULIDs: 26 characters of Crockford's Base32.
const ULID = /^[0-9A-HJKMNP-TV-Z]{26}$/;

const isUlid = (value: string | undefined): value is string => !!value && ULID.test(value);

const NodeLink = ({ id, children = undefined }: EntityLinkTitleProps) => (
  <LinkToNode nodeId={id}>{children}</LinkToNode>
);

const entityLinkResolvers: Array<EntityLinkResolver> = [
  pageLink('streams', 'stream', StreamTitle),
  pageLink('dashboards', 'dashboard'),
  pageLink('searches', 'search'),
  pageLink('event-notifications', 'notification'),
  pageLink('index-sets', 'index_set'),
  pageLink('inputs', 'input'),
  pageLink('pipelines', 'pipeline'),
  pageLink('pipeline-rules', 'pipeline_rule'),
  {
    uriSegment: 'events',
    // The sidebar gets the event's event definition from the event.
    resolve: ([id]) =>
      isUlid(id) ? { onClick: ({ openSidebar }) => openSidebar(SidebarEventDetails(id, undefined)) } : null,
  },
  { uriSegment: 'event-definitions', resolve: ([id]) => (isObjectId(id) ? { id, Link: EventDefinitionLink } : null) },
  // Node ids can be set in the node id file, so there is no format to check: the link checks the cluster's nodes.
  { uriSegment: 'nodes', resolve: ([id]) => (id ? { id, Link: NodeLink } : null) },
];

export default entityLinkResolvers;
