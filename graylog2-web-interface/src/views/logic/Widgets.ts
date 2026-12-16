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
import { PluginStore } from 'graylog-web-plugin/plugin';

import type { DefaultWidgetExport, WidgetDefinition, WidgetExports } from 'views/types';
import Widget from 'views/logic/widgets/Widget';
import type WidgetConfig from 'views/logic/widgets/WidgetConfig';
import type { WidgetType, WidgetTypes } from 'views/logic/widgets/WidgetTypes';
import { TIMESTAMP_FIELD, DEFAULT_MESSAGE_FIELDS } from 'views/Constants';
import generateId from 'logic/generateId';
import BarVisualizationConfig, {
  DEFAULT_BARMODE,
} from 'views/logic/aggregationbuilder/visualizations/BarVisualizationConfig';
import { DEFAULT_AXIS_TYPE } from 'views/logic/aggregationbuilder/visualizations/XYVisualization';
import { DEFAULT_AXIS_KEY } from 'views/components/visualizations/Constants';

import pivotForField from './searchtypes/aggregation/PivotGenerator';
import AggregationWidget from './aggregationbuilder/AggregationWidget';
import AggregationWidgetConfig from './aggregationbuilder/AggregationWidgetConfig';
import MessageWidget from './widgets/MessagesWidget';
import MessageWidgetConfig from './widgets/MessagesWidgetConfig';
import type { Decorator } from './widgets/MessagesWidgetConfig';
import Series from './aggregationbuilder/Series';
import FieldType from './fieldtypes/FieldType';

const widgetsKey = 'enterpriseWidgets' as const;

const _findWidgetDefinition = (type: string) =>
  PluginStore.exports(widgetsKey).find((widget) => widget.type.toLocaleUpperCase() === type.toLocaleUpperCase());

export function widgetDefinition(type: string) {
  const typeDefinition = _findWidgetDefinition(type);

  if (typeDefinition) {
    return typeDefinition;
  }

  const defaultType = _findWidgetDefinition('default');

  if (defaultType) {
    return defaultType;
  }

  throw new Error(`Neither a widget of type "${type}" nor a default widget are registered!`);
}

const findWidgetExport = <K extends WidgetType>(type: K) =>
  PluginStore.exports(widgetsKey).find((entry): entry is WidgetExports[K] => entry.type === type);

const defaultWidgetExport = () => {
  const defaultExport = PluginStore.exports(widgetsKey).find(
    (entry): entry is DefaultWidgetExport => entry.type === 'default',
  );

  if (!defaultExport) {
    throw new Error('No default widget is registered!');
  }

  return defaultExport;
};

type WidgetDefinitionCallback<R> = <Config extends WidgetConfig>(
  widget: Widget<string, Config>,
  definition: WidgetDefinition<Config>,
) => R;

const withKnownWidgetDefinition = <K extends WidgetType, R>(
  widget: Widget<K, WidgetTypes[K]>,
  definition: WidgetExports[K],
  callback: WidgetDefinitionCallback<R>,
) => callback(widget, definition);

// Passes the widget with the definition of its type, falling back to the default definition for unknown widgets.
export const withWidgetDefinition = <R>(widget: Widget, callback: WidgetDefinitionCallback<R>): R => {
  if (Widget.isKnown(widget)) {
    const definition = findWidgetExport(widget.type);

    if (definition) {
      return withKnownWidgetDefinition(widget, definition, callback);
    }
  }

  return callback(widget, defaultWidgetExport());
};

export const resultHistogram = (id: string = generateId()) =>
  AggregationWidget.builder()
    .id(id)
    .config(
      AggregationWidgetConfig.builder()
        .columnPivots([])
        .rowPivots([pivotForField(TIMESTAMP_FIELD, new FieldType('date', [], []))])
        .series([Series.forFunction('count()')])
        .sort([])
        .visualization('bar')
        .visualizationConfig(
          BarVisualizationConfig.create(DEFAULT_BARMODE, DEFAULT_AXIS_TYPE, {
            [DEFAULT_AXIS_KEY]: { title: 'Count' },
            xaxis: { title: 'Time Range' },
          }),
        )
        .rollup(true)
        .build(),
    )
    .build();

export const allMessagesTable = (id: string = generateId(), decorators: Array<Decorator> = []) =>
  MessageWidget.builder()
    .id(id)
    .config(
      MessageWidgetConfig.builder()
        .fields(DEFAULT_MESSAGE_FIELDS)
        .showMessageRow(true)
        .showSummary(true)
        .decorators(decorators)
        .build(),
    )
    .build();
