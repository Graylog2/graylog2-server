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

import type Widget from 'views/logic/widgets/Widget';
import type { QueryId } from 'views/logic/queries/Query';
import type Query from 'views/logic/queries/Query';
import type { FiltersType } from 'views/types';

import type { ViewStateMap } from './View';
import View from './View';
import type ViewState from './ViewState';

// Dashboards have no search filters on the query level, so we move them to the widgets, where they are visible and editable.
const mergeFilters = (widgetFilters: FiltersType | null | undefined, searchFilters: FiltersType | null | undefined) => {
  if (!searchFilters?.size) {
    return widgetFilters;
  }

  const existingFilters = widgetFilters ?? List();
  const existingIds = existingFilters.map((filter) => filter.id).toSet();

  return existingFilters.concat(searchFilters.filter((filter) => !filter.id || !existingIds.has(filter.id))).toList();
};

const ViewTransformer = (searchView: View): View => {
  const queryMap: Map<QueryId, Query> = Map(searchView.search.queries.map((q) => [q.id, q]));
  const newViewStateMap: ViewStateMap = (searchView.state || Map())
    .map((viewState: ViewState, queryId: string) => {
      const { timerange, query, filter = Map(), filters: searchFilters } = queryMap.get(queryId);

      const streams = (filter ? filter.get('filters', List()) : List())
        .filter((value) => Map.isMap(value) && value.get('type') === 'stream')
        .map((value) => value.get('id'))
        .toList()
        .toArray();

      const widgets: List<Widget> = viewState.widgets
        .map((widget: Widget) =>
          widget
            .toBuilder()
            .timerange(timerange)
            .query(query)
            .streams(streams)
            .filters(mergeFilters(widget.filters, searchFilters))
            .build(),
        )
        .toList();

      return viewState.toBuilder().widgets(widgets).build();
    })
    .toMap();
  // Remove query string and search filters attached to the existing search query
  const newQueries = searchView.search.queries
    .map((query) =>
      query
        .toBuilder()
        .query({ ...query.query, query_string: '' })
        .filters(query.filters?.size ? List() : query.filters)
        .build(),
    )
    .toSet();
  const newSearch = searchView.search.toBuilder().queries(newQueries).build();

  return searchView.toBuilder().newId().type(View.Type.Dashboard).state(newViewStateMap).search(newSearch).build();
};

export default ViewTransformer;
