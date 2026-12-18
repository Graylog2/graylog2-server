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
import type { DefaultWidgetExport, WidgetDefinition, WidgetExport } from 'views/types';
import type Widget from 'views/logic/widgets/Widget';
import type { WidgetType } from 'views/logic/widgets/WidgetTypes';

const widgetExportDefaults = {
  visualizationComponent: () => null,
  editComponent: () => null,
  needsControlledHeight: () => false,
  searchTypes: () => [],
};

export const createWidget = <K extends WidgetType>(type: K): WidgetExport<K> => ({ ...widgetExportDefaults, type });

export const createDefaultWidget = (): DefaultWidgetExport => ({ ...widgetExportDefaults, type: 'default' });

// Implementation for mocking `withWidgetDefinition`, passing every widget the given definition.
export const mockWithWidgetDefinition =
  (definition: Partial<WidgetDefinition>) =>
  (widget: Widget, callback: (widget: Widget, definition: WidgetDefinition) => unknown) =>
    callback(widget, { ...createDefaultWidget(), ...definition });
