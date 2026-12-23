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
import { Map } from 'immutable';

import isDeepEqual from 'stores/isDeepEqual';
import Widget, { type WidgetState } from 'views/logic/widgets/Widget';
import TextWidgetConfig from 'views/logic/widgets/TextWidgetConfig';
import type { TimeRange } from 'views/logic/queries/Query';
import type { QueryString } from 'views/logic/queries/types';
import type { FiltersType } from 'views/types';

export default class TextWidget extends Widget<'text', TextWidgetConfig> {
  static type = 'text' as const;

  static defaultTitle = 'Untitled Text Widget';

  constructor(
    id: string,
    config: TextWidgetConfig,
    filter: string | undefined | null,
    timerange: TimeRange | undefined | null,
    query: QueryString | undefined | null,
    streams: Array<string>,
    streamCategories: Array<string>,
    filters?: FiltersType,
    description?: string,
    context?: string,
    emptyState?: string,
  ) {
    super(
      id,
      TextWidget.type,
      config,
      filter,
      timerange,
      query,
      streams,
      streamCategories,
      filters,
      description,
      context,
      emptyState,
    );
  }

  static fromJSON(value: WidgetState) {
    const {
      id,
      config,
      filter,
      timerange,
      query,
      streams,
      stream_categories,
      filters,
      description,
      context,
      empty_state,
    } = value;

    return new TextWidget(
      id,
      TextWidgetConfig.fromJSON(config),
      filter,
      timerange,
      query,
      streams,
      stream_categories,
      filters,
      description,
      context,
      empty_state,
    );
  }

  equals(other: any) {
    if (other instanceof TextWidget) {
      return (
        this._value.id === other.id &&
        this._value.config.equals(other.config) &&
        isDeepEqual(this.emptyState, other.emptyState)
      );
    }

    return false;
  }

  equalsForSearch(other: any) {
    return other instanceof TextWidget && this._value.config.equalsForSearch(other.config);
  }

  toBuilder() {
    const {
      id,
      config,
      filter,
      timerange,
      query,
      streams,
      stream_categories,
      filters,
      description,
      context,
      empty_state,
    } = this._value;

    // eslint-disable-next-line @typescript-eslint/no-use-before-define
    return new Builder(
      Map({
        id,
        config,
        filter,
        timerange,
        query,
        streams,
        stream_categories,
        filters,
        description,
        context,
        empty_state,
      }),
    );
  }

  static builder() {
    // eslint-disable-next-line @typescript-eslint/no-use-before-define
    return new Builder();
  }
}

class Builder extends Widget.Builder {
  build() {
    const {
      id,
      config,
      filter,
      timerange,
      query,
      streams,
      stream_categories,
      filters,
      description,
      context,
      empty_state,
    } = this.value.toObject();

    return new TextWidget(
      id,
      config,
      filter,
      timerange,
      query,
      streams,
      stream_categories,
      filters,
      description,
      context,
      empty_state,
    );
  }
}
