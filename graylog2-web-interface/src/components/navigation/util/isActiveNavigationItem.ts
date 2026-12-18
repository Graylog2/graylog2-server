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

import type { PageNavigation } from 'graylog-web-plugin/plugin';

import isActiveRoute from 'components/navigation/util/isActiveRoute';

const matchesPageNavigation = (path: string, { children }: PageNavigation) =>
  children.some((item) => isActiveRoute(path, item.path, item.exactPathMatch));

// A navigation item is also active on the sibling tabs of the page navigation it links to.
const isActiveNavigationItem = (
  pathname: string,
  path: string,
  end: boolean,
  pageNavigations: Array<PageNavigation>,
) => {
  if (isActiveRoute(pathname, path, end)) {
    return true;
  }

  if (end) {
    return false;
  }

  const pageNavigationTitles = pageNavigations
    .filter((pageNavigation) => matchesPageNavigation(path, pageNavigation))
    .map(({ description }) => description);

  return pageNavigations.some(
    (pageNavigation) =>
      pageNavigationTitles.includes(pageNavigation.description) && matchesPageNavigation(pathname, pageNavigation),
  );
};

export default isActiveNavigationItem;
