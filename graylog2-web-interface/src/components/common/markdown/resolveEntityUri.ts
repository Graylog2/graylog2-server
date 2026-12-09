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
import type { EntityLinkResolver } from 'graylog-web-plugin/plugin';

export type EntityLinkResolution = NonNullable<ReturnType<EntityLinkResolver['resolve']>>;

const SCHEME = 'entity';
// Stored by notebooks.
const LEGACY_SCHEME = 'graylog';

export const ENTITY_SCHEMES = [SCHEME, LEGACY_SCHEME];

// For patterns that find entity links in text; matched case-insensitively.
export const ENTITY_URI_PREFIX = String.raw`(?:${SCHEME}:(?:\/\/\/)?|${LEGACY_SCHEME}:\/\/\/)`;
const ENTITY_URI = new RegExp(String.raw`^${ENTITY_URI_PREFIX}([^/]+)(?:\/(.+))?$`, 'i');
const ENTITY_SCHEME = new RegExp(`^(?:${ENTITY_SCHEMES.join('|')}):`, 'i');

export const isEntityUri = (uri: string) => ENTITY_SCHEME.test(uri);

/**
 * Parses an entity URI and delegates resolution to the first {@link EntityLinkResolver} in the supplied registry
 * that claims its segment. Returns the resolver's result: an entity descriptor `{ grnType, id }` that
 * callers can turn into a route, an `{ onClick }` handler the link should invoke when activated, or `{ id, Link }`
 * with a component that renders the link itself.
 *
 * Entity URIs are `entity:<segment>(/<more>...)`, with scheme and segment matched case-insensitively.
 * `entity:///<segment>/...` and the legacy `graylog:///<segment>/...` that notebooks store are read the same way.
 * `entity://<host>/...` is not: a host is reserved for entities of another Graylog.
 *
 * Returns `null` when the URI isn't an entity URI of this Graylog, no resolver claims its segment, or the matching
 * resolver declines.
 */
const resolveEntityUri = (uri: string, resolvers: ReadonlyArray<EntityLinkResolver>): EntityLinkResolution | null => {
  const match: RegExpExecArray | null = ENTITY_URI.exec(uri);

  if (!match) {
    return null;
  }

  const [, uriSegment, trailing] = match;
  const trailingSegments = trailing?.split('/') ?? [];

  const resolver = resolvers.find((candidate) => candidate.uriSegment.toLowerCase() === uriSegment.toLowerCase());

  if (!resolver) {
    return null;
  }

  return resolver.resolve([trailingSegments.at(-1)]);
};

export default resolveEntityUri;
