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
import { useContext } from 'react';
import styled from 'styled-components';
import URI from 'urijs';

import { Link } from 'components/common';
import usePluginEntities from 'hooks/usePluginEntities';
import { useGetEntityRoute } from 'routing/hooks/useShowRouteForEntity';
import ExternalLink from 'components/common/ExternalLink';
import RightSidebarContext from 'contexts/RightSidebarContext';

import resolveEntityUri, { isEntityUri } from './resolveEntityUri';
import type { EntityLinkResolution } from './resolveEntityUri';

type Props = {
  href: string;
  children?: React.ReactNode;
};

type OnClickHandler = Extract<EntityLinkResolution, { onClick: unknown }>['onClick'];
type TitleComponent = Extract<EntityLinkResolution, { grnType: string }>['Title'];
type LinkComponent = Extract<EntityLinkResolution, { Link: unknown }>['Link'];
type ResolvedLink =
  | { to: string; id: string; Title?: TitleComponent }
  | { onClick: OnClickHandler }
  | { id: string; Link: LinkComponent };

const isRelativeUrl = (href: string) => new URI(href).is('relative');

const useResolvedEntityLink = (href: string): ResolvedLink | null => {
  const resolvers = usePluginEntities('markdown.entityLinkResolvers');
  const getEntityRoute = useGetEntityRoute();

  if (!isEntityUri(href)) {
    return null;
  }

  const resolved = resolveEntityUri(href, resolvers);

  if (!resolved) {
    return null;
  }

  if ('onClick' in resolved) {
    return { onClick: resolved.onClick };
  }

  if ('Link' in resolved) {
    return resolved;
  }

  return { to: getEntityRoute(resolved.id, resolved.grnType), id: resolved.id, Title: resolved.Title };
};

// No `href`: the target is an entity URI the browser cannot resolve, so exposing it would
// offer a broken "open in new tab" and show the internal URI on hover. `role`, `tabIndex` and the
// key handler keep the link reachable without one, and `cursor` restores what `a[href]` supplied.
const SidebarLink = styled.a`
  cursor: pointer;
`;

// Also for resolvers whose links open the sidebar only sometimes, e.g. depending on a permission. Shows the text
// where there is no sidebar, e.g. on pages rendered for a PDF or dashboards in full screen.
export const OnClickLink = ({ handler, children }: { handler: OnClickHandler; children: React.ReactNode }) => {
  const sidebar = useContext(RightSidebarContext);

  if (!sidebar) {
    return <>{children}</>;
  }

  const openInSidebar = () => handler({ openSidebar: sidebar.openSidebar });

  return (
    <SidebarLink
      role="link"
      tabIndex={0}
      onClick={openInSidebar}
      onKeyDown={(event: React.KeyboardEvent) => {
        if (event.key === 'Enter') {
          openInSidebar();
        }
      }}>
      {children}
    </SidebarLink>
  );
};

const MarkdownLink = ({ href, children = null }: Props) => {
  const resolved = useResolvedEntityLink(href);

  if (resolved && 'to' in resolved) {
    const { to, id, Title } = resolved;

    return <Link to={to}>{Title ? <Title id={id}>{children}</Title> : children}</Link>;
  }

  if (resolved && 'onClick' in resolved) {
    return <OnClickLink handler={resolved.onClick}>{children}</OnClickLink>;
  }

  if (resolved && 'Link' in resolved) {
    const { id, Link: ResolvedLinkComponent } = resolved;

    return <ResolvedLinkComponent id={id}>{children}</ResolvedLinkComponent>;
  }

  // The browser cannot open an entity URI, e.g. one with a shortened id or of an entity type no plugin links.
  if (isEntityUri(href)) {
    return <>{children}</>;
  }

  if (isRelativeUrl(href)) {
    return <Link to={href}>{children}</Link>;
  }

  return <ExternalLink href={href}>{children}</ExternalLink>;
};

export default MarkdownLink;
