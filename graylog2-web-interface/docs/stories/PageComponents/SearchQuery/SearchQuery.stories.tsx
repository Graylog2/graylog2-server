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
import { useRef, useState } from 'react';
import styled from 'styled-components';
import type { Meta, StoryObj } from '@storybook/react-webpack5';
import { MemoryRouter } from 'react-router-dom';
import * as Immutable from 'immutable';
import { Form, Formik } from 'formik';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';

import UserDateTimeProvider from 'contexts/UserDateTimeProvider';
import FormWarningsProvider from 'contexts/FormWarningsProvider';
import HotkeysProvider from 'contexts/HotkeysProvider';
import CurrentUserContext from 'contexts/CurrentUserContext';
import User from 'logic/users/User';
import type { SearchesConfig } from 'components/search/SearchConfig';
import {
  Button,
  ButtonGroup,
  ButtonToolbar,
  DropdownButton,
  FormControl,
  InputGroup,
  MenuItem,
} from 'components/bootstrap';
import { HoverForHelp, Icon } from 'components/common';
import { MoreActionsIcon } from 'components/common/MoreActions';
import RefreshControls from 'components/common/RefreshControls';
import AutoRefreshContext from 'views/components/contexts/AutoRefreshContext';
import type { RefreshConfig } from 'views/components/contexts/AutoRefreshContext';
import TimeRangeFilter from 'views/components/searchbar/time-range-filter';
import StreamsFilter from 'views/components/searchbar/StreamsFilter';
import SearchButton from 'views/components/searchbar/SearchButton';
import BasicQueryInput from 'views/components/searchbar/queryinput/BasicQueryInput';
import QueryHistoryButton from 'views/components/searchbar/QueryHistoryButton';
import PluggableSearchBarControls from 'views/components/searchbar/PluggableSearchBarControls';
import { SearchFilterExplanation } from 'views/components/searchbar/SearchFilterBanner';
import QueryValidationDisplay from 'views/components/searchbar/queryvalidation/QueryValidationDisplay';
import type { QueryValidationState } from 'views/components/searchbar/queryvalidation/types';
import type { Editor } from 'views/components/searchbar/queryinput/ace-types';
import type { StreamsAndCategoriesSelection } from 'views/components/common/StreamsAndCategoriesFilter';
import type { TimeRange, NoTimeRangeOverride } from 'views/logic/queries/Query';
import {
  SEARCH_BAR_GAP,
  SearchBarContainer,
  SearchButtonAndQuery,
  SearchInputAndValidationContainer,
  SearchQueryRow,
  TimeRangeRow,
} from 'views/components/searchbar/SearchBarLayout';

// Mirrors views/components/SearchBar.tsx with its real parts. The search page's store, the server validation,
// the autocompletion and the saved search menu are left out, so the parts are wired with local state.

const PLACEHOLDER =
  'Type your search query here and press enter. E.g.: ("not found" AND http) OR http_response_code:[400 TO 404]';

const STREAMS = [
  { key: 'Default stream', value: 'default' },
  { key: 'Firewall logs', value: 'firewall' },
  { key: 'Nginx access logs', value: 'nginx' },
];

const REFRESH_INTERVALS: Array<[string, string]> = [
  ['PT5S', '5 seconds'],
  ['PT30S', '30 seconds'],
  ['PT1M', '1 minute'],
  ['PT5M', '5 minutes'],
];

const SYNTAX_ERROR: QueryValidationState = {
  status: 'ERROR',
  explanations: [
    {
      id: 'unbalanced-quotes',
      errorType: 'ParseException',
      errorTitle: 'Parse Exception',
      errorMessage: 'Cannot parse query, cause: unbalanced quotes',
      beginLine: 1,
      endLine: 1,
      beginColumn: 0,
      endColumn: 12,
    },
  ],
  context: { searched_index_ranges: [] },
};

// The search configuration the server would return, with the time range presets of the search bar.
const SEARCH_CONFIG: SearchesConfig = {
  quick_access_timerange_presets: [
    { id: 'preset-5m', timerange: { type: 'relative', from: 300 }, description: '5 minutes' },
    { id: 'preset-15m', timerange: { type: 'relative', from: 900 }, description: '15 minutes' },
    { id: 'preset-1h', timerange: { type: 'relative', from: 3600 }, description: '1 hour' },
    { id: 'preset-1d', timerange: { type: 'relative', from: 86400 }, description: '1 day' },
  ],
  relative_timerange_options: { PT5M: 'Search in the last 5 minutes', PT1H: 'Search in the last 1 hour' },
  surrounding_timerange_options: { PT1S: '1 second', PT1M: '1 minute' },
  surrounding_filter_fields: ['source'],
  analysis_disabled_fields: [],
  auto_refresh_timerange_options: Object.fromEntries(REFRESH_INTERVALS),
  default_auto_refresh_option: 'PT5S',
  query_time_range_limit: 'PT0S',
  cancel_after_seconds: 0,
};

// An admin, like in the EntityDataTable stories. The time range picker checks the user's permissions.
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

const createQueryClient = () => {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false, staleTime: Infinity } } });
  queryClient.setQueryData(
    ['system', 'cluster_config', 'org.graylog2.indexer.searches.SearchesClusterConfig'],
    SEARCH_CONFIG,
  );

  return queryClient;
};

const StreamsAndRefresh = styled.div`
  display: flex;
  gap: ${SEARCH_BAR_GAP};
  flex: 1.5;
`;

// Stand-in for SearchActionsMenu, which needs a saved search. Same buttons, without their modals.
const SavedSearchButtons = () => (
  <ButtonGroup aria-label="Search Meta Buttons">
    <Button title="Save search">
      <Icon name="save" type="regular" /> Save
    </Button>
    <Button title="Load a previously saved search">
      <Icon name="folder" type="regular" /> Load
    </Button>
    <Button title="Share" disabled>
      <Icon name="person_add" />
    </Button>
    <Button title="Open search actions dropdown">
      <MoreActionsIcon />
    </Button>
  </ButtonGroup>
);

// Stand-ins for the search filters and parameters of Graylog Enterprise, which Storybook can't load.
// Same markup as SearchFilterBar and Parameters, without their popovers and dialogs.
const ControlsRow = styled.div`
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: ${SEARCH_BAR_GAP};
`;

const Control = styled.div(
  ({ theme }) => `
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: ${theme.spacings.xs};
`,
);

const ParameterInput = styled(FormControl)`
  width: 160px;
`;

// The actions of the search sidebar (sidebarSections, UndoNavItem and RedoNavItem), shown as a toolbar.
const SIDEBAR_SECTIONS = [
  { icon: 'info', title: 'Description' },
  { icon: 'add', title: 'Create' },
  { icon: 'format_paragraph', title: 'Highlighting' },
  { icon: 'subscript', title: 'Fields' },
] as const;

const SidebarActions = () => (
  <ButtonToolbar>
    <ButtonGroup>
      {SIDEBAR_SECTIONS.map(({ icon, title }) => (
        <Button key={title} bsSize="small" title={title} aria-label={title}>
          <Icon size="sm" name={icon} />
        </Button>
      ))}
    </ButtonGroup>
    <ButtonGroup>
      <Button bsSize="small" title="Undo" aria-label="Undo">
        <Icon size="sm" name="undo" />
      </Button>
      <Button bsSize="small" title="Redo" aria-label="Redo" disabled>
        <Icon size="sm" name="redo" />
      </Button>
    </ButtonGroup>
  </ButtonToolbar>
);

const EnterpriseFilters = ({ sidebarActions }: { sidebarActions: boolean }) => (
  <Control>
    Filters
    <HoverForHelp title="Search Filters" trigger={['click']}>
      <SearchFilterExplanation />
    </HoverForHelp>
    <ButtonGroup>
      <Button bsSize="small" title="Create new filter">
        <Icon size="sm" name="add" />
      </Button>
      <Button bsSize="small" title="Load filter">
        <Icon size="sm" name="folder" />
      </Button>
    </ButtonGroup>
    {sidebarActions && <SidebarActions />}
  </Control>
);

const EnterpriseParameters = () => (
  <Control>
    Parameters
    <Button bsSize="small" title="Declare parameters">
      <Icon size="sm" name="add" />
    </Button>
    <InputGroup bsSize="small">
      <InputGroup.Button>
        <DropdownButton id="parameter-dropdown-source-ip" bsSize="small" title="Source IP">
          <MenuItem>Edit</MenuItem>
          <MenuItem>Delete</MenuItem>
          <MenuItem divider />
          <MenuItem>Copy to clipboard</MenuItem>
        </DropdownButton>
      </InputGroup.Button>
      <ParameterInput type="text" bsSize="small" aria-label="Source IP" placeholder="Value" />
    </InputGroup>
  </Control>
);

// Without Enterprise, the real row shows a disabled preview of the filters.
const FiltersAndParameters = ({ enterprise, sidebarActions }: { enterprise: boolean; sidebarActions: boolean }) =>
  enterprise ? (
    <ControlsRow>
      <EnterpriseFilters sidebarActions={sidebarActions} />
      <EnterpriseParameters />
    </ControlsRow>
  ) : (
    <PluggableSearchBarControls />
  );

const AutoRefreshProvider = ({ children }: React.PropsWithChildren) => {
  const [refreshConfig, setRefreshConfig] = useState<RefreshConfig | null>(null);
  const value = {
    refreshConfig,
    animationId: 'story',
    startAutoRefresh: (interval: number) => setRefreshConfig({ interval, enabled: true }),
    stopAutoRefresh: () => setRefreshConfig((config) => (config ? { ...config, enabled: false } : null)),
    restartAutoRefresh: () => {},
  };

  return <AutoRefreshContext.Provider value={value}>{children}</AutoRefreshContext.Provider>;
};

type Props = {
  initialQuery?: string;
  error?: QueryValidationState;
  enterprise?: boolean;
  /** Shows the actions of the search sidebar next to the filters. */
  sidebarActions?: boolean;
};

type FormValues = {
  timerange: TimeRange | NoTimeRangeOverride;
  streamsAndCategories: StreamsAndCategoriesSelection;
  queryString: string;
};

const SearchQuery = ({ initialQuery = '', error = undefined, enterprise = true, sidebarActions = true }: Props) => {
  const editorRef = useRef<Editor>(null);
  const initialValues: FormValues = {
    timerange: { type: 'relative', from: 300 },
    streamsAndCategories: { streams: [], categories: [] },
    queryString: initialQuery,
  };

  return (
    <AutoRefreshProvider>
      <FormWarningsProvider>
        {/* Like SearchBarForm, a form holds the values. The time range buttons and Enter in the query submit it. */}
        <Formik<FormValues> initialValues={initialValues} onSubmit={() => {}}>
          {({ values, dirty, setFieldValue, submitForm }) => (
            <Form>
              <SearchBarContainer>
                <TimeRangeRow>
                  <TimeRangeFilter
                    limitDuration={0}
                    value={values.timerange}
                    onChange={(timeRange) => setFieldValue('timerange', timeRange)}
                  />
                  <StreamsAndRefresh>
                    <StreamsFilter
                      value={values.streamsAndCategories}
                      streams={STREAMS}
                      streamCategories={[]}
                      onChange={(selection) => setFieldValue('streamsAndCategories', selection)}
                    />
                    <RefreshControls
                      humanName="Search"
                      disable={false}
                      intervalOptions={REFRESH_INTERVALS}
                      isLoadingMinimumInterval={false}
                      minimumRefreshInterval="PT1S"
                      defaultInterval="PT5S"
                    />
                  </StreamsAndRefresh>
                </TimeRangeRow>
                <SearchQueryRow>
                  <SearchButtonAndQuery>
                    <SearchButton dirty={dirty} disabled={error?.status === 'ERROR'} />
                    <SearchInputAndValidationContainer>
                      <BasicQueryInput
                        ref={editorRef}
                        value={values.queryString}
                        placeholder={PLACEHOLDER}
                        error={error}
                        onChange={(newQuery) => {
                          setFieldValue('queryString', newQuery);

                          return Promise.resolve(newQuery);
                        }}
                        onExecute={() => submitForm()}
                      />
                      <QueryValidationDisplay queryStringErrors={error} />
                      <QueryHistoryButton editorRef={editorRef} />
                    </SearchInputAndValidationContainer>
                  </SearchButtonAndQuery>
                  <SavedSearchButtons />
                </SearchQueryRow>
                <FiltersAndParameters enterprise={enterprise} sidebarActions={sidebarActions} />
              </SearchBarContainer>
            </Form>
          )}
        </Formik>
      </FormWarningsProvider>
    </AutoRefreshProvider>
  );
};

const meta = {
  title: 'Page Components/SearchQuery',
  component: SearchQuery,
  parameters: { layout: 'padded', controls: { include: ['sidebarActions'] } },
  args: { sidebarActions: true },
  argTypes: { sidebarActions: { control: 'boolean' } },
  // The parts send telemetry, which reads the current route, show times in the user's time zone,
  // register keyboard shortcuts, and read the search configuration, preloaded here because Storybook has no server.
  decorators: [
    (Story) => (
      <QueryClientProvider client={createQueryClient()}>
        <MemoryRouter>
          <UserDateTimeProvider tz="Europe/Berlin">
            <CurrentUserContext.Provider value={storyUser}>
              <HotkeysProvider>
                <Story />
              </HotkeysProvider>
            </CurrentUserContext.Provider>
          </UserDateTimeProvider>
        </MemoryRouter>
      </QueryClientProvider>
    ),
  ],
} satisfies Meta<typeof SearchQuery>;

export default meta;
type Story = StoryObj<typeof meta>;

/** The search bar of the Search page. */
export const Default: Story = {};

/** A query with a syntax error: the error is marked in the query, and the icon opens its explanation. */
export const WithError: Story = {
  name: 'With error',
  args: { initialQuery: '"not found AND http', error: SYNTAX_ERROR },
};

/** Without Graylog Enterprise: the filters are a disabled preview, and there are no parameters. */
export const WithoutEnterprise: Story = {
  name: 'Without Enterprise',
  args: { enterprise: false },
};
