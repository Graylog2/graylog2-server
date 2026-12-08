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

import type WidgetPosition from 'views/logic/widgets/WidgetPosition';
import type { ViewsDispatch } from 'views/stores/useViewsDispatch';
import type { GetState, WidgetPositions } from 'views/types';
import { selectWidgetPositions } from 'views/logic/slices/widgetSelectors';
import {
  selectActiveQuery,
  selectActiveViewState,
  selectWidget,
  selectWidgets,
} from 'views/logic/slices/viewSelectors';
import { updateViewState } from 'views/logic/slices/viewSlice';
import type Widget from 'views/logic/widgets/Widget';
import type WidgetConfig from 'views/logic/widgets/WidgetConfig';
import generateId from 'logic/generateId';
import { setTitle } from 'views/logic/slices/titlesActions';
import TitleTypes from 'views/stores/TitleTypes';
import WidgetFormattingSettings from 'views/logic/aggregationbuilder/WidgetFormattingSettings';
import GenerateNextPosition from 'views/logic/views/GenerateNextPosition';
import normalizeViewState from 'views/logic/views/normalizeViewState';
import { setNewWidget } from 'views/logic/slices/widgetsSlice';

export const updateWidgetPositions =
  (newWidgetPositions: WidgetPositions) => (dispatch: ViewsDispatch, getState: GetState) => {
    const activeQuery = selectActiveQuery(getState());
    const activeViewState = selectActiveViewState(getState());
    const newViewState = activeViewState.toBuilder().widgetPositions(newWidgetPositions).build();

    return dispatch(updateViewState(activeQuery, newViewState));
  };

export const updateWidgetPosition =
  (id: string, newWidgetPosition: WidgetPosition) => (dispatch: ViewsDispatch, getState: GetState) => {
    const widgetPositions = selectWidgetPositions(getState());
    const newWidgetPositions = { ...widgetPositions, [id]: newWidgetPosition };

    return dispatch(updateWidgetPositions(newWidgetPositions));
  };

export const updateWidgets = (newWidgets: Immutable.List<Widget>) => (dispatch: ViewsDispatch, getState: GetState) => {
  const activeQuery = selectActiveQuery(getState());
  const activeViewState = selectActiveViewState(getState());
  const newViewState = activeViewState.toBuilder().widgets(newWidgets).build();

  const newViewStateNormalized = normalizeViewState(newViewState);

  return dispatch(updateViewState(activeQuery, newViewStateNormalized));
};

// With a title, the widget is added with it in one change, which a single undo reverts.
export const addWidget =
  (widget: Widget, position?: WidgetPosition, title?: string) =>
  async (dispatch: ViewsDispatch, getState: GetState) => {
    if (widget.id === undefined) {
      throw new Error('Unable to add widget without id to query.');
    }

    const widgets = selectWidgets(getState());
    const widgetPositions = Immutable.Map(selectWidgetPositions(getState()));
    const newWidgets = widgets.push(widget);
    const newWidgetPositions = position
      ? widgetPositions.set(widget.id, position)
      : GenerateNextPosition(widgetPositions, newWidgets.toArray());

    const activeQuery = selectActiveQuery(getState());
    const activeViewState = selectActiveViewState(getState());
    const titles = title ? activeViewState.titles.setIn([TitleTypes.Widget, widget.id], title) : activeViewState.titles;
    const newViewState = activeViewState
      .toBuilder()
      .widgetPositions(newWidgetPositions)
      .widgets(newWidgets)
      .titles(titles)
      .build();

    const result = dispatch(updateViewState(activeQuery, newViewState)).then(() => widget.id);
    dispatch(setNewWidget(widget.id));

    return result;
  };

export const updateWidget = (id: string, updatedWidget: Widget) => (dispatch: ViewsDispatch, getState: GetState) => {
  const widgets = selectWidgets(getState());
  const newWidgets = widgets.map((widget) => (widget.id === id ? updatedWidget : widget)).toList();

  return dispatch(updateWidgets(newWidgets));
};

export const updateWidgetConfig =
  (id: string, newWidgetConfig: WidgetConfig) => (dispatch: ViewsDispatch, getState: GetState) => {
    const widget = selectWidget(id)(getState());
    const newWidget = widget.toBuilder().config(newWidgetConfig).build();

    return dispatch(updateWidget(id, newWidget));
  };

export const duplicateWidget =
  (widgetId: string, widgetTitle: string) => async (dispatch: ViewsDispatch, getState: GetState) => {
    const widget = selectWidget(widgetId)(getState());

    if (!widget) {
      throw new Error(`Unable to duplicate widget with id "${widgetId}", it is not found.`);
    }

    const activeQuery = selectActiveQuery(getState());

    const duplicatedWidget = widget.duplicate(generateId());

    return dispatch(addWidget(duplicatedWidget)).then(() =>
      dispatch(setTitle(activeQuery, 'widget', duplicatedWidget.id, `${widgetTitle} (copy)`)),
    );
  };

export const removeWidget = (widgetId: string) => async (dispatch: ViewsDispatch, getState: GetState) => {
  const widgets = selectWidgets(getState());
  const newWidgets = widgets.filter((widget) => widget.id !== widgetId).toList();

  return dispatch(updateWidgets(newWidgets));
};

export const setChartColor =
  (widgetId: string, name: string, color: string) => (dispatch: ViewsDispatch, getState: GetState) => {
    const widget = selectWidget(widgetId)(getState());
    const formattingSettings: WidgetFormattingSettings =
      widget?.config?.formattingSettings ?? WidgetFormattingSettings.empty();
    const { chartColors } = formattingSettings;

    const newWidget = widget
      .toBuilder()
      .config(
        widget.config
          .toBuilder()
          .formattingSettings(
            formattingSettings
              .toBuilder()
              .chartColors({ ...chartColors, [name]: color })
              .build(),
          )
          .build(),
      )
      .build();

    return dispatch(updateWidget(widgetId, newWidget));
  };

export const setWidgetTitle =
  (widgetId: string, newTitle: string) => async (dispatch: ViewsDispatch, getState: GetState) => {
    const activeQuery = selectActiveQuery(getState());

    return dispatch(setTitle(activeQuery, 'widget', widgetId, newTitle));
  };

export const updateDescription = (widget: Widget, newDescription: string) => async (dispatch: ViewsDispatch) => {
  const updatedWidget = widget.withDescription(newDescription);

  return dispatch(updateWidget(widget.id, updatedWidget));
};

export const updateEmptyState = (widget: Widget, text: string | undefined) => async (dispatch: ViewsDispatch) => {
  const emptyState = text?.trim() ? text : undefined;

  return dispatch(updateWidget(widget.id, widget.withEmptyState(emptyState)));
};
