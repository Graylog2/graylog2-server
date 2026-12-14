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
import React, { useMemo, useState } from 'react';
import * as Immutable from 'immutable';
import { MemoryRouter } from 'react-router-dom';
import type { Meta, StoryObj } from '@storybook/react-webpack5';

import { Button, ButtonToolbar, Label, MenuItem } from 'components/bootstrap';
import EntityDataTable, { MoreActions } from 'components/common/EntityDataTable';
import PaginatedList from 'components/common/PaginatedList';
import IconButton from 'components/common/IconButton';
import type { ColumnRenderers, ColumnSchema } from 'components/common/EntityDataTable';
import type { ExpandedSectionRenderers } from 'components/common/EntityDataTable/types';
import CurrentUserContext from 'contexts/CurrentUserContext';
import User from 'logic/users/User';
import type { Sort } from 'stores/PaginationTypes';

// ─── Storybook-only setup ──────────────────────────────────────────────────
// EntityDataTable checks column permissions against the current user and reads the router location,
// so the stories provide a mock admin user and an in-memory router.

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

// ─── Sample data ───────────────────────────────────────────────────────────

type Stream = {
  id: string;
  title: string;
  description: string;
  index_set: string;
  status: string;
};

const STREAMS: Array<Stream> = [
  {
    id: '1',
    title: 'Firewall events',
    description: 'Events from perimeter firewalls',
    index_set: 'Security',
    status: 'Running',
  },
  {
    id: '2',
    title: 'Authentication logs',
    description: 'Login attempts across all hosts',
    index_set: 'Security',
    status: 'Running',
  },
  {
    id: '3',
    title: 'Web access logs',
    description: 'Nginx and Apache access logs',
    index_set: 'Default',
    status: 'Paused',
  },
  {
    id: '4',
    title: 'Application errors',
    description: 'Errors reported by internal services',
    index_set: 'Default',
    status: 'Running',
  },
  {
    id: '5',
    title: 'DNS queries',
    description: 'Queries from internal resolvers',
    index_set: 'Network',
    status: 'Running',
  },
];

// Many streams for the pagination examples: the five above, repeated with a number in the title.
const MANY_STREAMS: Array<Stream> = Array.from({ length: 137 }, (_, index) => {
  const stream = STREAMS[index % STREAMS.length];

  return {
    ...stream,
    id: `stream-${index + 1}`,
    title: `${stream.title} ${Math.floor(index / STREAMS.length) + 1}`,
  };
});

const COLUMN_SCHEMAS: Array<ColumnSchema> = [
  { id: 'title', title: 'Title', type: 'STRING', sortable: true },
  { id: 'description', title: 'Description', type: 'STRING', sortable: true },
  { id: 'index_set', title: 'Index set', type: 'STRING', sortable: true },
  { id: 'status', title: 'Status', type: 'STRING', sortable: true },
];

const DEFAULT_COLUMNS = ['title', 'description', 'index_set', 'status'];

// ─── Interactive wrapper ───────────────────────────────────────────────────
// Keeps sort and layout in local state so sorting, column visibility and ordering work in Storybook.

type DemoProps = {
  withBulkSelection?: boolean;
  lockPausedRows?: boolean;
  withRowActions?: boolean;
  withMoreActions?: boolean;
  expandedSections?: number;
  withStatusLabels?: boolean;
  noColumnReordering?: boolean;
  withPageSizeSelect?: boolean;
  withPagination?: boolean;
  parentHeight?: number;
};

const renderRowActions = (withMoreActions: boolean) => () => (
  <ButtonToolbar>
    <IconButton name="edit" title="Edit" variant="light" size="xs" />
    {withMoreActions && (
      <MoreActions>
        <MenuItem>Duplicate</MenuItem>
        <MenuItem>Pause</MenuItem>
        <MenuItem divider />
        <MenuItem>Delete</MenuItem>
      </MoreActions>
    )}
  </ButtonToolbar>
);

// The sections of an expanded row, in the order they're added. With more than one, the expanded row shows tabs.
const SECTIONS: ExpandedSectionRenderers<Stream> = {
  details: {
    title: 'Details',
    content: ({ description, index_set }) => (
      <p>
        {description}. Messages are stored in the <b>{index_set}</b> index set.
      </p>
    ),
  },
  // Not available for paused streams, so their rows have one tab less.
  rules: {
    title: 'Rules',
    content: ({ title }) => <p>Messages are routed to {title} when they match one of its 3 stream rules.</p>,
    actions: () => (
      <Button bsSize="xs" bsStyle="default">
        Add rule
      </Button>
    ),
    isAvailable: ({ status }) => status !== 'Paused',
  },
  outputs: {
    title: 'Outputs',
    content: ({ title }) => <p>{title} forwards its messages to 2 outputs.</p>,
  },
  throughput: {
    title: 'Throughput',
    content: () => <p>On average, 1,250 messages per second in the last hour.</p>,
  },
  permissions: {
    title: 'Permissions',
    content: () => <p>Shared with the Security team and 3 users.</p>,
  },
};

const MAX_SECTIONS = Object.keys(SECTIONS).length;

const sectionRenderers = (count: number) =>
  count > 0 ? Object.fromEntries(Object.entries(SECTIONS).slice(0, count)) : undefined;

const STATUS_RENDERERS: ColumnRenderers<Stream> = {
  attributes: {
    status: {
      renderCell: (status: string) => <Label bsStyle={status === 'Running' ? 'success' : 'warning'}>{status}</Label>,
      staticWidth: 100,
    },
  },
};

const EntityDataTableDemo = ({
  withBulkSelection = false,
  lockPausedRows = false,
  withRowActions = true,
  withMoreActions = false,
  expandedSections = 0,
  withStatusLabels = false,
  noColumnReordering = false,
  withPageSizeSelect = false,
  withPagination = false,
  parentHeight = 0,
}: DemoProps) => {
  const [activeSort, setActiveSort] = useState<Sort>({ attributeId: 'title', direction: 'asc' });
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [layoutPreferences, setLayoutPreferences] = useState<{
    attributes?: { [attributeId: string]: { status: 'show' | 'hide'; width?: number } };
    order?: Array<string>;
  }>({});

  // Sorts all streams, then shows the current page. With PaginatedEntityTable, the server does both.
  const sortedStreams = useMemo(
    () =>
      [...(withPagination ? MANY_STREAMS : STREAMS)].sort((a, b) => {
        const result = String(a[activeSort.attributeId]).localeCompare(String(b[activeSort.attributeId]), undefined, {
          numeric: true,
        });

        return activeSort.direction === 'asc' ? result : -result;
      }),
    [activeSort, withPagination],
  );
  const entities = withPagination ? sortedStreams.slice((page - 1) * pageSize, page * pageSize) : sortedStreams;

  const onPageSizeChange = (newPageSize: number) => {
    setPage(1);
    setPageSize(newPageSize);
  };

  const renderTable = (pagination?: React.ReactNode) => (
    <EntityDataTable<Stream>
      entities={entities}
      columnSchemas={COLUMN_SCHEMAS}
      columnRenderers={withStatusLabels ? STATUS_RENDERERS : undefined}
      defaultDisplayedColumns={DEFAULT_COLUMNS}
      defaultColumnOrder={DEFAULT_COLUMNS}
      entityAttributesAreCamelCase={false}
      activeSort={activeSort}
      onSortChange={setActiveSort}
      layoutPreferences={layoutPreferences}
      onLayoutPreferencesChange={async (prefs) => setLayoutPreferences((cur) => ({ ...cur, ...prefs }))}
      onResetLayoutPreferences={async () => setLayoutPreferences({})}
      onChangeSlicing={() => {}}
      footer={pagination}
      noColumnReordering={noColumnReordering}
      noPageSizeSelect={!withPageSizeSelect}
      pageSize={withPageSizeSelect ? pageSize : undefined}
      onPageSizeChange={withPageSizeSelect ? onPageSizeChange : undefined}
      entityActions={withRowActions ? renderRowActions(withMoreActions) : undefined}
      expandedSectionRenderers={sectionRenderers(expandedSections)}
      bulkSelection={
        withBulkSelection
          ? {
              actions: (
                <Button bsSize="xs" bsStyle="danger">
                  Delete Selected
                </Button>
              ),
              isEntitySelectable: lockPausedRows ? ({ status }) => status !== 'Paused' : undefined,
            }
          : undefined
      }
    />
  );

  // Like PaginatedEntityTable: the page size select is in the table header, so PaginatedList doesn't show its own,
  // and the page navigation is in the footer of the table.
  const content = withPagination ? (
    <PaginatedList
      totalItems={sortedStreams.length}
      activePage={page}
      pageSize={pageSize}
      showPageSizeSelect={false}
      useQueryParameter={false}
      onChange={(newPage, newPageSize) => {
        setPage(newPage);
        setPageSize(newPageSize);
      }}>
      {({ pagination }) => renderTable(pagination)}
    </PaginatedList>
  ) : (
    renderTable()
  );

  // The table fills the height of its parent, if the parent has one.
  return parentHeight > 0 ? <div style={{ height: parentHeight }}>{content}</div> : content;
};

// ─── Stories ───────────────────────────────────────────────────────────────

const meta = {
  title: 'Components/Data Display/EntityDataTable',
  component: EntityDataTableDemo,
  decorators: [
    (Story) => (
      <MemoryRouter>
        <CurrentUserContext.Provider value={storyUser}>
          <Story />
        </CurrentUserContext.Provider>
      </MemoryRouter>
    ),
  ],
  argTypes: {
    withRowActions: { control: 'boolean', description: 'Show an action button at the end of each row' },
    withMoreActions: {
      control: 'boolean',
      description: 'Add a More actions menu to the row actions',
      if: { arg: 'withRowActions' },
    },
    withBulkSelection: { control: 'boolean', description: 'Show row checkboxes and a bulk action' },
    lockPausedRows: {
      control: 'boolean',
      description: 'Make paused streams not selectable (`isEntitySelectable`)',
      if: { arg: 'withBulkSelection' },
    },
    expandedSections: {
      control: { type: 'range', min: 0, max: MAX_SECTIONS, step: 1 },
      description:
        "Number of sections of an expanded row (`expandedSectionRenderers`), up to 5. With 0, rows aren't expandable. With more than one, the expanded row shows a tab per section. The Rules section isn't available for paused streams, so their rows have one tab less.",
    },
    withStatusLabels: {
      control: 'boolean',
      description: 'Render the Status column with a custom cell renderer (`columnRenderers`)',
    },
    noColumnReordering: { control: 'boolean', description: 'Turn off dragging columns to reorder them' },
    withPageSizeSelect: { control: 'boolean', description: 'Show the page size select next to the column settings' },
    parentHeight: {
      control: { type: 'range', min: 0, max: 900, step: 20 },
      description:
        'Height of the parent in px. The table fills it: the rows scroll below the header, and the footer stays at the bottom. With 0, the parent has no height and the table is as high as its rows.',
    },
    withPagination: {
      control: 'boolean',
      description: 'Show 137 streams in pages, with the page navigation of `PaginatedList` in the table footer',
    },
  },
} satisfies Meta<typeof EntityDataTableDemo>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {
  args: { withRowActions: true, withBulkSelection: false },
};

export const WithBulkSelection: Story = {
  args: { withRowActions: true, withBulkSelection: true },
};

export const WithExpandableRows: Story = {
  args: { withRowActions: true, expandedSections: 2 },
};

export const WithPagination: Story = {
  args: { withRowActions: true, withPageSizeSelect: true, withPagination: true },
};

export const FillParentHeight: Story = {
  name: 'Fill Parent Height',
  args: { withRowActions: true, withPageSizeSelect: true, withPagination: true, parentHeight: 400 },
};

export const Playground: Story = {
  args: {
    withRowActions: true,
    withMoreActions: true,
    withBulkSelection: true,
    lockPausedRows: false,
    expandedSections: 5,
    withStatusLabels: true,
    noColumnReordering: false,
    withPageSizeSelect: true,
    withPagination: true,
    parentHeight: 600,
  },
};
