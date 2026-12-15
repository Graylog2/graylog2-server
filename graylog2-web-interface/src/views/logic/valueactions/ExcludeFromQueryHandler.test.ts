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
import * as Immutable from 'immutable';

import { MISSING_BUCKET_NAME, TIMESTAMP_FIELD } from 'views/Constants';
import { createSearch } from 'fixtures/searches';
import SearchExecutionState from 'views/logic/search/SearchExecutionState';
import type { RootState } from 'views/types';
import mockDispatch from 'views/test/mockDispatch';
import { updateQueryString } from 'views/logic/slices/viewSlice';
import type Widget from 'views/logic/widgets/Widget';
import FieldType from 'views/logic/fieldtypes/FieldType';

import ExcludeFromQueryHandler from './ExcludeFromQueryHandler';

import GlobalOverride from '../search/GlobalOverride';
import Query from '../queries/Query';
import type { ViewType } from '../views/View';
import View from '../views/View';

const createQuery = (queryString: string) =>
  Query.builder().id('queryId').query({ type: 'elasticsearch', query_string: queryString }).build();

jest.mock('views/logic/slices/viewSlice', () => ({
  ...jest.requireActual('views/logic/slices/viewSlice'),
  updateQueryString: jest.fn(() => Promise.resolve()),
}));

describe('ExcludeFromQueryHandler', () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  const defaultView = createSearch();

  const createViewWithQuery = (query: Query, type: ViewType = View.Type.Search) => {
    const { search } = defaultView;

    return defaultView
      .toBuilder()
      .type(type)
      .search(search.toBuilder().queries([query]).build())
      .build();
  };

  const mockRootState = {
    searchExecution: { executionState: SearchExecutionState.empty() },
  };

  it('adds exclusion term to query', async () => {
    const query = createQuery('');
    const view = createViewWithQuery(query);
    const state = { ...mockRootState, view: { view } } as RootState;
    const dispatch = mockDispatch(state);

    await dispatch(
      ExcludeFromQueryHandler({
        queryId: 'queryId',
        field: 'something',
        value: 'other',
      }),
    );

    expect(updateQueryString).toHaveBeenCalledWith('queryId', 'NOT something:other');
  });

  it('formats a single Graylog-managed timestamp value in the Graylog indexer format', async () => {
    const query = createQuery('');
    const view = createViewWithQuery(query);
    const state = { ...mockRootState, view: { view } } as RootState;
    const dispatch = mockDispatch(state);

    await dispatch(
      ExcludeFromQueryHandler({
        queryId: 'queryId',
        field: TIMESTAMP_FIELD,
        value: '2019-01-17T11:00:09.025Z',
        type: new FieldType('date', [], []),
      }),
    );

    expect(updateQueryString).toHaveBeenCalledWith('queryId', 'NOT timestamp:"2019-01-17 11:00:09.025"');
  });

  it('keeps the ISO 8601 format when excluding a dynamically mapped date value', async () => {
    const query = createQuery('');
    const view = createViewWithQuery(query);
    const state = { ...mockRootState, view: { view } } as RootState;
    const dispatch = mockDispatch(state);

    await dispatch(
      ExcludeFromQueryHandler({
        queryId: 'queryId',
        field: 'custom_date',
        value: '2019-01-17T11:00:09.025Z',
        type: new FieldType('date', [], []),
      }),
    );

    expect(updateQueryString).toHaveBeenCalledWith('queryId', 'NOT custom_date:"2019-01-17T11:00:09.025Z"');
  });

  it('replaces `*` query completely', async () => {
    const query = createQuery('*');
    const view = createViewWithQuery(query);
    const state = { ...mockRootState, view: { view } } as RootState;
    const dispatch = mockDispatch(state);

    await dispatch(
      ExcludeFromQueryHandler({
        queryId: 'queryId',
        field: 'foo',
        value: 'bar',
      }),
    );

    expect(updateQueryString).toHaveBeenCalledWith('queryId', 'NOT foo:bar');
  });

  it('appends negated term to existing query', async () => {
    const query = createQuery('answer:42');
    const view = createViewWithQuery(query);
    const state = { ...mockRootState, view: { view } } as RootState;
    const dispatch = mockDispatch(state);

    await dispatch(
      ExcludeFromQueryHandler({
        queryId: 'queryId',
        field: 'do',
        value: 'panic',
      }),
    );

    expect(updateQueryString).toHaveBeenCalledWith('queryId', 'answer:42 AND NOT do:panic');
  });

  it('combines array field values in a negated field scoped OR clause', async () => {
    const query = createQuery('answer:42');
    const view = createViewWithQuery(query);
    const state = { ...mockRootState, view: { view } } as RootState;
    const dispatch = mockDispatch(state);

    await dispatch(
      ExcludeFromQueryHandler({
        queryId: 'queryId',
        field: 'associated_assets',
        value: ['id1', 'id2', 'id3'],
        type: new FieldType('associated-assets', [], []),
      }),
    );

    expect(updateQueryString).toHaveBeenCalledWith(
      'queryId',
      'answer:42 AND NOT (associated_assets:(id1 OR id2 OR id3))',
    );
  });

  it('appends _exists_ fragment for proper field in case of missing bucket in input', async () => {
    const query = createQuery('answer:42');
    const view = createViewWithQuery(query);
    const state = { ...mockRootState, view: { view } } as RootState;
    const dispatch = mockDispatch(state);

    await dispatch(
      ExcludeFromQueryHandler({
        queryId: 'queryId',
        field: 'do',
        value: MISSING_BUCKET_NAME,
      }),
    );

    expect(updateQueryString).toHaveBeenCalledWith('queryId', 'answer:42 AND _exists_:do');
  });

  it('excludes a value across all groupings as a negated OR group', async () => {
    const query = createQuery('answer:42');
    const view = createViewWithQuery(query);
    const state = { ...mockRootState, view: { view } } as RootState;
    const dispatch = mockDispatch(state);

    await dispatch(
      ExcludeFromQueryHandler({
        queryId: 'queryId',
        field: 'source',
        value: 'a',
        contexts: {
          widget: { config: { visualization: 'network' } } as unknown as Widget,
          valuePath: [{ source: 'a' }, { target: 'a' }],
          valuePathOperator: 'OR',
        },
      }),
    );

    expect(updateQueryString).toHaveBeenCalledWith('queryId', 'answer:42 AND NOT (source:a OR target:a)');
  });

  it('negates the symmetric edge clause when the operator is EDGE', async () => {
    const query = createQuery('answer:42');
    const view = createViewWithQuery(query);
    const state = { ...mockRootState, view: { view } } as RootState;
    const dispatch = mockDispatch(state);

    await dispatch(
      ExcludeFromQueryHandler({
        queryId: 'queryId',
        field: 'source',
        value: 'a',
        contexts: {
          widget: { config: { visualization: 'network' } } as unknown as Widget,
          valuePath: [{ source: 'a' }, { target: 'b' }],
          valuePathOperator: 'EDGE',
        },
      }),
    );

    expect(updateQueryString).toHaveBeenCalledWith(
      'queryId',
      'answer:42 AND NOT ((source:a AND target:b) OR (source:b AND target:a))',
    );
  });

  it('escapes special characters in field value', async () => {
    const query = createQuery('*');
    const view = createViewWithQuery(query);
    const state = { ...mockRootState, view: { view } } as RootState;
    const dispatch = mockDispatch(state);

    await dispatch(
      ExcludeFromQueryHandler({
        queryId: 'queryId',
        field: 'something',
        value: 'foo && || : \\ / + - ! ( ) { } [ ] ^ " ~ * ? bar',
      }),
    );

    expect(updateQueryString).toHaveBeenCalledWith(
      'queryId',
      'NOT something:"foo && || : \\\\ / + - ! ( ) { } [ ] ^ \\" ~ * ? bar"',
    );
  });

  describe('for dashboards', () => {
    it('retrieves query string from global override', async () => {
      const query = createQuery('answer:42');
      const view = createViewWithQuery(query, View.Type.Dashboard);
      const state = {
        view: { view },
        searchExecution: {
          executionState: SearchExecutionState.create(
            Immutable.Map(),
            GlobalOverride.create(undefined, { type: 'elasticsearch', query_string: 'something' }),
          ),
        },
      } as RootState;
      const dispatch = mockDispatch(state);

      await dispatch(
        ExcludeFromQueryHandler({
          queryId: 'queryId',
          field: 'do',
          value: 'panic',
        }),
      );

      expect(updateQueryString).toHaveBeenCalledWith('queryId', 'something AND NOT do:panic');
    });
  });
});
