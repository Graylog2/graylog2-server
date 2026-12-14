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
import { useState } from 'react';
import * as Immutable from 'immutable';
import styled, { css } from 'styled-components';
import { MemoryRouter } from 'react-router-dom';
import type { Meta, StoryObj } from '@storybook/react-webpack5';

import { Button, Col, Row } from 'components/bootstrap';
import PageHeader from 'components/common/PageHeader';
import PageNavigation from 'components/common/PageNavigation';
import EntityDataTable from 'components/common/EntityDataTable';
import IconButton from 'components/common/IconButton';
import type { ColumnSchema } from 'components/common/EntityDataTable';
import PageContentLayout from 'components/layout/PageContentLayout';
import CurrentUserContext from 'contexts/CurrentUserContext';
import User from 'logic/users/User';
import type { Sort } from 'stores/PaginationTypes';

// ─── Storybook-only setup ──────────────────────────────────────────────────
// EntityDataTable checks column permissions against the current user and reads the router location.

const storyUser = User.builder()
  .id('storybook-user')
  .username('admin')
  .fullName('Administrator')
  .firstName('Administrator')
  .lastName('')
  .email('admin@example.org')
  .permissions(Immutable.List(['*']))
  .grnPermissions(Immutable.List())
  .roles(Immutable.Set(['Admin']))
  .readOnly(false)
  .external(false)
  .sessionActive(true)
  .sessionTimeoutMs(10000000000)
  .clientAddress('127.0.0.1')
  .accountStatus('enabled')
  .startpage(null)
  .build();

// Stands in for the window below the navigation, which PageContentLayout fills.
const Viewport = styled.div(
  ({ theme }) => css`
    height: 640px;
    background-color: ${theme.colors.global.background};
    border: 1px dashed ${theme.colors.gray[70]};
  `,
);

// Stands in for the product footer, which loads the version from the server. Same size and style.
const StoryFooter = styled.footer(
  ({ theme }) => css`
    box-sizing: content-box;
    height: 20px;
    padding-bottom: ${theme.spacings.sm};
    text-align: center;
    font-size: ${theme.fonts.size.small};
    color: ${theme.colors.gray[70]};
  `,
);

const Footer = () => <StoryFooter>Graylog 7.1.0 on graylog-server</StoryFooter>;

const NoNotifications = ({ children }: { children: React.ReactNode }) => <>{children}</>;

// ─── Sample data ───────────────────────────────────────────────────────────

type Stream = { id: string; title: string; description: string; index_set: string };

const STREAMS: Array<Stream> = [
  ['Firewall events', 'Events from the perimeter firewalls', 'Security'],
  ['Authentication logs', 'Logins and logouts of all systems', 'Security'],
  ['Web access logs', 'Requests to the public web servers', 'Default index set'],
  ['Application errors', 'Errors reported by internal services', 'Applications'],
  ['DNS queries', 'Queries to the internal DNS servers', 'Network'],
].map(([title, description, indexSet], index) => ({
  id: `stream-${index}`,
  title,
  description,
  index_set: indexSet,
}));

const COLUMN_SCHEMAS: Array<ColumnSchema> = [
  { id: 'title', title: 'Title', type: 'STRING', sortable: true },
  { id: 'description', title: 'Description', type: 'STRING', sortable: true },
  { id: 'index_set', title: 'Index set', type: 'STRING', sortable: true },
];

const COLUMNS = COLUMN_SCHEMAS.map(({ id }) => id);

const renderRowActions = () => <IconButton name="edit" title="Edit" variant="light" size="xs" />;

const StreamsTable = () => {
  const [activeSort, setActiveSort] = useState<Sort>({ attributeId: 'title', direction: 'asc' });
  const entities = [...STREAMS].sort((a, b) => {
    const result = a[activeSort.attributeId].localeCompare(b[activeSort.attributeId]);

    return activeSort.direction === 'asc' ? result : -result;
  });

  return (
    <EntityDataTable<Stream>
      entities={entities}
      columnSchemas={COLUMN_SCHEMAS}
      defaultDisplayedColumns={COLUMNS}
      defaultColumnOrder={COLUMNS}
      entityAttributesAreCamelCase={false}
      activeSort={activeSort}
      onSortChange={setActiveSort}
      layoutPreferences={{}}
      onLayoutPreferencesChange={async () => {}}
      onResetLayoutPreferences={async () => {}}
      onChangeSlicing={() => {}}
      noPageSizeSelect
      entityActions={renderRowActions}
    />
  );
};

// ─── Example page ──────────────────────────────────────────────────────────

// The subareas of the page, one tab each. The story's router starts on the first one.
const PAGE_NAVIGATION = [
  { description: 'Streams', path: '/streams' },
  { description: 'Outputs', path: '/outputs' },
  { description: 'Index sets', path: '/index-sets' },
];

/**
 * An entity list page, as the router renders it: `PageContentLayout` around the page's tabs, `PageHeader` and content.
 */
const PageLayoutExample = () => (
  <Viewport>
    <PageContentLayout FooterComponent={Footer} NotificationsComponent={NoNotifications}>
      <PageNavigation items={PAGE_NAVIGATION} />
      <PageHeader
        title="Streams"
        actions={
          <>
            <Button variant="light">Manage index sets</Button>
            <Button bsStyle="primary">Create stream</Button>
          </>
        }
      />
      <Row className="content">
        <Col md={12}>
          <StreamsTable />
        </Col>
      </Row>
    </PageContentLayout>
  </Viewport>
);

const meta = {
  title: 'Page Components/Page Layout',
  component: PageLayoutExample,
  parameters: {
    layout: 'padded',
  },
  decorators: [
    (Story) => (
      <MemoryRouter initialEntries={[PAGE_NAVIGATION[0].path]}>
        <CurrentUserContext.Provider value={storyUser}>
          <Story />
        </CurrentUserContext.Provider>
      </MemoryRouter>
    ),
  ],
} satisfies Meta<typeof PageLayoutExample>;

export default meta;
type Story = StoryObj<typeof meta>;

export const EntityListPage: Story = {
  name: 'Entity List Page',
};
