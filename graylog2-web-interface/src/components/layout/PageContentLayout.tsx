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
import styled from 'styled-components';
import { Outlet } from 'react-router-dom';

import WithGlobalAppNotifications from 'components/notifications/WithGlobalAppNotifications';
import { Grid } from 'components/bootstrap';
import Footer from 'components/layout/Footer';
import { ENTITY_DATA_TABLE_CLASS } from 'components/common/EntityDataTable/Constants';
import useFooterCustomization from 'brand-customization/useFooterCustomization';

type Props = React.PropsWithChildren<{
  className?: string;
  FooterComponent?: React.ComponentType;
  NotificationsComponent?: React.ComponentType<{ children: React.ReactNode }>;
}>;

const Container = styled.div(
  ({ theme }) => `
  display: flex;
  flex-direction: column;
  overflow: auto;
  height: 100%;
  width: 100%;

  /* Bottom gap is defined by the footer */
  padding: ${theme.spacings.sm} ${theme.spacings.sm} 0 ${theme.spacings.sm};
`,
);

// Smallest height of a section with a table, so the table stays usable when the page has little room left.
const TABLE_SECTION_MIN_HEIGHT = 300;

const StyledGrid = styled(Grid)`
  flex: 1;
  width: 100%;
  margin-bottom: 10px;

  /* A section with a table fills the remaining height of the page instead of wrapping the rows. The table fills the
     section, and its rows scroll inside it. Only pages with a table get the flex layout, so the margins on other
     pages stay as they are. */
  &:has(> .row.content .${ENTITY_DATA_TABLE_CLASS}) {
    display: flex;
    flex-direction: column;
  }

  > .row.content:has(.${ENTITY_DATA_TABLE_CLASS}) {
    display: flex;
    flex: 1 1 0;
    flex-direction: column;
    min-height: ${TABLE_SECTION_MIN_HEIGHT}px;

    > * {
      flex: 1 1 auto;
      min-height: 0;
    }
  }
`;

/*
 * Provides the basic layout for the page content section.
 * The section includes all page specific components, but not elements like the navigation or sidebar.
 */
const PageContentLayout = (
  {
    children = null,
    className = undefined,
    FooterComponent = Footer,
    NotificationsComponent = WithGlobalAppNotifications,
  }: Props,
  ref: React.ForwardedRef<HTMLDivElement>,
) => {
  const { enabled } = useFooterCustomization();

  return (
    <Container className={className} ref={ref}>
      <NotificationsComponent>
        <StyledGrid fluid className="page-content-grid">
          {children || <Outlet />}
        </StyledGrid>
        <>{enabled && <FooterComponent />}</>
      </NotificationsComponent>
    </Container>
  );
};

export default React.forwardRef(PageContentLayout);
