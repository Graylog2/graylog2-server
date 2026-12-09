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
import { List, Map } from 'immutable';

import Search from 'views/logic/search/Search';
import Query from 'views/logic/queries/Query';
import readJsonFixture from 'helpers/readJsonFixture';
import MessagesWidget from 'views/logic/widgets/MessagesWidget';
import MessagesWidgetConfig from 'views/logic/widgets/MessagesWidgetConfig';
import AggregationWidget from 'views/logic/aggregationbuilder/AggregationWidget';
import AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import TextWidget from 'views/logic/widgets/TextWidget';
import TextWidgetConfig from 'views/logic/widgets/TextWidgetConfig';
import type Widget from 'views/logic/widgets/Widget';
import type { SearchFilter } from 'views/types';

import type { ViewStateMap } from './View';
import View from './View';
import ViewState from './ViewState';
import ViewStateGenerator from './ViewStateGenerator';
import viewTransformer from './ViewTransformer';

jest.mock('@graylog/server-api', () => ({
  SearchDecorators: {
    get: jest.fn(() => Promise.resolve([])),
  },
}));

const readFixture = (fixtureName: string) => readJsonFixture(__dirname, fixtureName);

describe('ViewTransformer', () => {
  describe('transform with missing attributes', () => {
    it('should change the type', () => {
      const query = Query.builder().id('query-id').timerange({ type: 'relative', range: 365 }).build();

      const search = Search.builder().id('search-id').queries([query]).build();

      const searchView = View.builder().type(View.Type.Search).search(search).build();

      const dashboardView = viewTransformer(searchView);

      expect(dashboardView.type).toBe(View.Type.Dashboard);
    });

    it('should change the id', () => {
      const query = Query.builder().id('query-id').timerange({ type: 'relative', range: 365 }).build();

      const search = Search.builder().id('search-id').queries([query]).build();

      const searchView = View.builder().id('dead-beef').title('Breq').search(search).type(View.Type.Search).build();

      const dashboardView = viewTransformer(searchView);

      expect(dashboardView.id).not.toStrictEqual(searchView.id);
    });

    it('should add the timerange to the widget', async () => {
      const query = Query.builder().id('query-id').timerange({ type: 'relative', range: 365 }).build();

      const search = Search.builder().id('search-id').queries([query]).build();

      const viewState: ViewState = await ViewStateGenerator(View.Type.Search);

      const viewStateMap: ViewStateMap = Map({ 'query-id': viewState });
      const searchView = View.builder().type(View.Type.Search).state(viewStateMap).search(search).build();
      const dashboardView = viewTransformer(searchView);

      expect(dashboardView.state.get('query-id').widgets.first().timerange).toBe(query.timerange);
      expect(dashboardView.state.get('query-id').widgets.first().query).toBeUndefined();
      expect(dashboardView.state.get('query-id').widgets.first().streams).toStrictEqual([]);
    });

    it('should add the query to the widget', async () => {
      const query = Query.builder()
        .id('query-id')
        .query({ type: 'elasticsearch', query_string: 'author: "Karl Marx"' })
        .build();

      const search = Search.builder().id('search-id').queries([query]).build();

      const viewState: ViewState = await ViewStateGenerator(View.Type.Search);

      const viewStateMap: ViewStateMap = Map({ 'query-id': viewState });
      const searchView = View.builder().type(View.Type.Search).state(viewStateMap).search(search).build();
      const dashboardView = viewTransformer(searchView);

      expect(dashboardView.state.get('query-id').widgets.first().timerange).toBeUndefined();
      expect(dashboardView.state.get('query-id').widgets.first().query).toBe(query.query);
      expect(dashboardView.state.get('query-id').widgets.first().streams).toStrictEqual([]);
    });

    it('should add the streams to the widget', async () => {
      const query = Query.builder()
        .id('query-id')
        .filter(Map({ type: 'or', filters: List([Map({ type: 'stream', id: '1234-abcd' })]) }))
        .build();

      const search = Search.builder().id('search-id').queries([query]).build();

      const viewState: ViewState = await ViewStateGenerator(View.Type.Search);

      const viewStateMap: ViewStateMap = Map({ 'query-id': viewState });
      const searchView = View.builder().type(View.Type.Search).state(viewStateMap).search(search).build();
      const dashboardView = viewTransformer(searchView);

      expect(dashboardView.state.get('query-id').widgets.first().timerange).toBeUndefined();
      expect(dashboardView.state.get('query-id').widgets.first().query).toBeUndefined();
      expect(dashboardView.state.get('query-id').widgets.first().streams).toStrictEqual(['1234-abcd']);
    });

    it('should remove the query_string from search queries', async () => {
      const query = Query.builder()
        .id('query-id')
        .query({ type: 'elasticsearch', query_string: 'author: "Karl Marx"' })
        .build();

      const search = Search.builder().id('search-id').queries([query]).build();

      const searchView = View.builder().type(View.Type.Search).search(search).build();

      const dashboardView = viewTransformer(searchView);

      expect(dashboardView.search.queries.first().query).toEqual({ type: 'elasticsearch', query_string: '' });
    });
  });

  describe('search filters', () => {
    const inlineFilter: SearchFilter = { type: 'inlineQueryString', id: 'inline-filter', queryString: 'source:foo' };
    const negatedFilter: SearchFilter = {
      type: 'inlineQueryString',
      id: 'negated-filter',
      queryString: 'level:7',
      negation: true,
    };
    const disabledFilter: SearchFilter = {
      type: 'inlineQueryString',
      id: 'disabled-filter',
      queryString: 'http_method:GET',
      disabled: true,
    };
    const referencedFilter: SearchFilter = {
      type: 'referenced',
      id: 'referenced-filter',
      title: 'Saved filter',
      queryString: 'user:$username$',
    };
    const searchFilters = [inlineFilter, negatedFilter, disabledFilter, referencedFilter];

    const messagesWidget = MessagesWidget.builder()
      .id('messages-widget')
      .config(MessagesWidgetConfig.builder().build())
      .build();
    const aggregationWidget = AggregationWidget.builder()
      .id('aggregation-widget')
      .config(AggregationWidgetConfig.builder().build())
      .build();
    const textWidget = TextWidget.builder().id('text-widget').config(new TextWidgetConfig('Hello')).build();

    const createSearchView = (widgets: Array<Widget>, filters?: Array<SearchFilter>) => {
      const queryBuilder = Query.builder().id('query-id').timerange({ type: 'relative', range: 365 });
      const query = (filters ? queryBuilder.filters(filters) : queryBuilder).build();
      const search = Search.builder().id('search-id').queries([query]).build();
      const viewState = ViewState.create().toBuilder().widgets(widgets).build();

      return View.builder()
        .type(View.Type.Search)
        .state(Map({ 'query-id': viewState }))
        .search(search)
        .build();
    };

    const widgetFilters = (dashboardView: View) =>
      dashboardView.state
        .get('query-id')
        .widgets.map((widget) => widget.filters?.toArray())
        .toArray();

    it('should move the search filters to all widgets', () => {
      const dashboardView = viewTransformer(createSearchView([messagesWidget, aggregationWidget], searchFilters));

      expect(widgetFilters(dashboardView)).toEqual([searchFilters, searchFilters]);
    });

    it('should remove the search filters from search queries', () => {
      const dashboardView = viewTransformer(createSearchView([messagesWidget], searchFilters));

      expect(dashboardView.search.queries.first().filters.toArray()).toEqual([]);
    });

    it('should keep existing filters of a widget', () => {
      const ownFilter: SearchFilter = { type: 'inlineQueryString', id: 'own-filter', queryString: 'own:filter' };
      const widgetWithFilters = messagesWidget
        .toBuilder()
        .filters(List([ownFilter, inlineFilter]))
        .build();
      const dashboardView = viewTransformer(createSearchView([widgetWithFilters], [inlineFilter, negatedFilter]));

      expect(widgetFilters(dashboardView)).toEqual([[ownFilter, inlineFilter, negatedFilter]]);
    });

    it('should not change widget filters when the query has no search filters', () => {
      const ownFilter: SearchFilter = { type: 'inlineQueryString', id: 'own-filter', queryString: 'own:filter' };
      const widgetWithFilters = messagesWidget
        .toBuilder()
        .filters(List([ownFilter]))
        .build();
      const dashboardView = viewTransformer(createSearchView([widgetWithFilters, aggregationWidget]));

      expect(widgetFilters(dashboardView)).toEqual([[ownFilter], []]);
    });

    it('should handle widgets without search types', () => {
      const dashboardView = viewTransformer(createSearchView([messagesWidget, textWidget], [inlineFilter]));

      expect(
        dashboardView.state
          .get('query-id')
          .widgets.map((widget) => widget.id)
          .toArray(),
      ).toEqual(['messages-widget', 'text-widget']);
      expect(widgetFilters(dashboardView)[0]).toEqual([inlineFilter]);
    });
  });

  describe('transform with all attributes', () => {
    it('should transform a view with search from a json fixture', () => {
      const viewFixture = View.fromJSON(readFixture('./ViewTransformer.view.fixture.json'));
      const searchFixture = Search.fromJSON(readFixture('./ViewTransformer.search.fixture.json'));
      const searchView = viewFixture.toBuilder().search(searchFixture).build();
      const dashboardView = viewTransformer(searchView);

      expect(dashboardView).toMatchSnapshot({
        _value: {
          id: expect.any(String),
        },
      });
    });
  });
});
