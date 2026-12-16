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
import flatten from 'lodash/flatten';

import type { Dashboards } from '@graylog/server-api';

import type Widget from 'views/logic/widgets/Widget';
import defaultTitle from 'views/components/defaultTitle';
import generateObjectId from 'logic/generateObjectId';
import type { StubResponse } from 'util/UtilityTypes';

import type { ViewStateJson } from './ViewState';
import ViewState from './ViewState';
import type { WidgetMapping } from './types';

import type Search from '../search/Search';
import type { SearchType as QuerySearchType } from '../queries/SearchType';
import type { QueryId } from '../queries/Query';

export type Properties = Array<string>;

export type PluginMetadata = {
  name: string;
  url: string;
};
export type Requirements = { [key: string]: PluginMetadata } | {};
export type ViewStateMap = Immutable.Map<QueryId, ViewState>;

export type SearchType = 'SEARCH';
export type DashboardType = 'DASHBOARD';
export type ViewType = SearchType | DashboardType;

type InternalState = {
  id: string;
  type: ViewType;
  title: string;
  summary: string;
  description: string;
  search: Search;
  properties: Properties;
  state: ViewStateMap;
  createdAt: Date;
  owner: string;
  requires: Requirements;
  favorite: boolean;
  lastUpdatedAt: Date;
  entitySource?: EntitySource;
  scope?: string;
};

type ViewSummaryJson = StubResponse<typeof Dashboards.views>['elements'][number];
type EntitySource = ViewSummaryJson['_entity_source'];

export type ViewJson = {
  id: string;
  type: ViewType;
  title: string;
  summary: string;
  description: string;
  search_id: string;
  properties: Properties;
  state: { [key: string]: ViewStateJson };
  created_at: string;
  owner: string;
  requires: Requirements;
  favorite: boolean;
  last_updated_at: string;
  _entity_source?: EntitySource;
  _scope?: string;
};

export default class View {
  static Type = {
    Search: 'SEARCH',
    Dashboard: 'DASHBOARD',
  } as const;

  _value: InternalState;

  constructor(
    id: string,
    type: ViewType,
    title: string,
    summary: string,
    description: string,
    search: Search,
    properties: Properties,
    state: ViewStateMap,
    createdAt: Date,
    owner: string,
    requires: Requirements,
    favorite: boolean,
    lastUpdatedAt: Date,
    entitySource: EntitySource,
    scope: string,
  ) {
    this._value = {
      id,
      type,
      title,
      summary,
      description,
      search,
      properties: Immutable.fromJS(properties),
      state: Immutable.fromJS(state),
      createdAt,
      owner,
      requires,
      favorite,
      lastUpdatedAt,
      entitySource,
      scope,
    };
  }

  static create(): View {
    // eslint-disable-next-line @typescript-eslint/no-use-before-define
    return new Builder().createdAt(new Date()).build();
  }

  get id(): string {
    return this._value.id;
  }

  get type(): ViewType {
    return this._value.type;
  }

  get title(): string {
    return this._value.title;
  }

  get summary(): string {
    return this._value.summary;
  }

  get description(): string {
    return this._value.description;
  }

  get search(): Search {
    return this._value.search;
  }

  get properties(): Properties {
    return this._value.properties;
  }

  get state(): ViewStateMap {
    return this._value.state;
  }

  get createdAt(): Date {
    return this._value.createdAt;
  }

  get widgetMapping(): WidgetMapping {
    return (this.state || Immutable.Map())
      .valueSeq()
      .map((s) => s.widgetMapping)
      .reduce((prev, cur) => Immutable.fromJS(prev).merge(Immutable.fromJS(cur)));
  }

  get owner(): string {
    return this._value.owner;
  }

  get requires(): Requirements {
    return this._value.requires || {};
  }

  get favorite(): boolean {
    return this._value.favorite || false;
  }

  get lastUpdatedAt(): Date {
    return this._value.lastUpdatedAt;
  }

  get entitySource(): EntitySource {
    return this._value.entitySource;
  }

  get scope(): string | undefined {
    return this._value.scope;
  }

  getSearchTypeByWidgetId(widgetId: string): QuerySearchType | undefined | null {
    const widgetMapping = this.state.map((state) => state.widgetMapping).flatten(true);
    const searchTypeId = widgetMapping.get(widgetId).first();

    if (!searchTypeId) {
      throw new Error(`Search type for widget with id ${widgetId} does not exist`);
    }

    const searchTypes = flatten(this.search.queries.map((query) => query.searchTypes).toArray());

    return searchTypes.find((entry) => entry && entry.id && entry.id === searchTypeId);
  }

  getWidgetTitleByWidget(widget: Widget) {
    const widgetTitles = this.state.flatMap((state) => state.titles.get('widget'));
    const _defaultTitle = defaultTitle(widget);

    return widgetTitles.get(widget.id) || _defaultTitle;
  }

  toBuilder(): Builder {
    const {
      id,
      title,
      summary,
      description,
      search,
      properties,
      state,
      createdAt,
      owner,
      requires,
      type,
      favorite,
      lastUpdatedAt,
      entitySource,
      scope,
    } = this._value;

    // eslint-disable-next-line @typescript-eslint/no-use-before-define
    return new Builder(
      Immutable.Map({
        id,
        title,
        summary,
        description,
        search,
        properties,
        state,
        createdAt,
        owner,
        requires,
        type,
        favorite,
        lastUpdatedAt,
        entitySource,
        scope,
      }),
    );
  }

  toJSON() {
    const { id, type, title, summary, description, search, properties, state, createdAt, owner } = this._value;

    return {
      id,
      type,
      title,
      summary,
      description,
      search_id: search.id,
      properties,
      state,
      created_at: createdAt,
      owner,
    } as unknown as ViewJson;
  }

  static fromJSON(value: ViewJson | ViewSummaryJson): View {
    const {
      id,
      type,
      title,
      summary,
      description,
      properties,
      created_at,
      owner,
      requires,
      favorite,
      last_updated_at,
      _entity_source,
      _scope,
    } = value;
    const state = 'state' in value ? value.state : undefined;
    const viewState: ViewStateMap = Immutable.Map(state).map(ViewState.fromJSON).toMap();
    const createdAtDate = new Date(created_at);
    const lastUpdatedAtDate = last_updated_at ? new Date(last_updated_at) : undefined;

    return View.create()
      .toBuilder()
      .id(id)
      .type(type)
      .title(title)
      .summary(summary)
      .description(description)
      .properties(properties)
      .state(viewState)
      .createdAt(createdAtDate)
      .owner(owner)
      .requires(requires)
      .favorite(favorite)
      .lastUpdatedAt(lastUpdatedAtDate)
      .entitySource(_entity_source)
      .scope(_scope)
      .build();
  }

  static builder(): Builder {
    // eslint-disable-next-line @typescript-eslint/no-use-before-define
    return new Builder();
  }
}

type InternalBuilderState = Immutable.Map<string, any>;

class Builder {
  value: InternalBuilderState;

  constructor(value: InternalBuilderState = Immutable.Map()) {
    this.value = value;
  }

  id(value: string): Builder {
    return new Builder(this.value.set('id', value));
  }

  toNewView(): Builder {
    return new Builder(this.value.set('id', undefined).set('title', undefined));
  }

  type(value: ViewType): Builder {
    return new Builder(this.value.set('type', value));
  }

  newId(): Builder {
    return this.id(generateObjectId());
  }

  title(value: string): Builder {
    return new Builder(this.value.set('title', value));
  }

  summary(value: string): Builder {
    return new Builder(this.value.set('summary', value));
  }

  description(value: string): Builder {
    return new Builder(this.value.set('description', value));
  }

  search(value: Search): Builder {
    return new Builder(this.value.set('search', value));
  }

  properties(value: Properties): Builder {
    return new Builder(this.value.set('properties', value));
  }

  state(value: ViewStateMap | { [key: string]: ViewState }): Builder {
    return new Builder(this.value.set('state', Immutable.Map(value)));
  }

  createdAt(value: Date): Builder {
    return new Builder(this.value.set('createdAt', value));
  }

  lastUpdatedAt(value: Date): Builder {
    return new Builder(this.value.set('lastUpdatedAt', value));
  }

  entitySource(value: EntitySource): Builder {
    return new Builder(this.value.set('entitySource', value));
  }

  scope(value: string | undefined): Builder {
    return new Builder(this.value.set('scope', value));
  }

  owner(value: string): Builder {
    return new Builder(this.value.set('owner', value));
  }

  requires(value: Requirements): Builder {
    return new Builder(this.value.set('requires', value));
  }

  favorite(value: boolean): Builder {
    return new Builder(this.value.set('favorite', value));
  }

  build(): View {
    const {
      id,
      type,
      title,
      summary,
      description,
      search,
      properties,
      state,
      createdAt,
      owner,
      requires,
      favorite,
      lastUpdatedAt,
      entitySource,
      scope,
    } = this.value.toObject();

    return new View(
      id,
      type,
      title,
      summary,
      description,
      search,
      properties,
      state,
      createdAt,
      owner,
      requires,
      favorite,
      lastUpdatedAt,
      entitySource,
      scope,
    );
  }
}
