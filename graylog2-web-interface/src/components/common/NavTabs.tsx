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

import { LinkContainer } from 'components/common';
import TabBar, { TabButton } from 'components/common/TabBar';
import useLocation from 'routing/useLocation';

type Props = {
  items: Array<{
    description: string;
    path: string;
    exactPathMatch?: boolean;
    BadgeComponent?: React.ComponentType<{ text: string }>;
  }>;
};

// Tabs that navigate between the subareas of a page. Each tab is a link, the one matching the URL is active.
const NavTabs = ({ items }: Props) => {
  const { pathname } = useLocation();

  return (
    <TabBar activeKey={pathname}>
      {items.map(({ path, description, exactPathMatch, BadgeComponent }) => (
        <LinkContainer to={path} relativeActive={!exactPathMatch} key={path}>
          <TabButton bsStyle="transparent" showOverflow>
            {BadgeComponent ? <BadgeComponent text={description} /> : description}
          </TabButton>
        </LinkContainer>
      ))}
    </TabBar>
  );
};

export default NavTabs;
