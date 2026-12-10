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

import asMock from 'helpers/mocking/AsMock';
import { createDefaultWidget, createWidget } from 'views/logic/WidgetTestHelpers';
import Widget from 'views/logic/widgets/Widget';
import TestWidget from 'views/test/TestWidget';

import { widgetDefinition, withWidgetDefinition } from './Widgets';

jest.mock('graylog-web-plugin/plugin', () => ({
  PluginStore: {
    exports: jest.fn(),
  },
}));

const testWidgetDefinition = createWidget(TestWidget.type);
const textWidgetDefinition = createWidget('text');
const defaultWidgetDefinition = createDefaultWidget();

describe('Widgets', () => {
  describe('widgetDefinition', () => {
    it('returns widget definition if present', () => {
      asMock(PluginStore.exports).mockReturnValue([textWidgetDefinition, testWidgetDefinition]);

      expect(widgetDefinition(TestWidget.type)).toEqual(testWidgetDefinition);
    });

    it('returns default definition if widget type is not present', () => {
      asMock(PluginStore.exports).mockReturnValue([textWidgetDefinition, defaultWidgetDefinition]);

      expect(widgetDefinition(TestWidget.type)).toEqual(defaultWidgetDefinition);
    });

    it('throws error if widget type and default type are not present', () => {
      asMock(PluginStore.exports).mockReturnValue([textWidgetDefinition]);

      expect(() => widgetDefinition(TestWidget.type)).toThrow(
        'Neither a widget of type "test-widget" nor a default widget are registered!',
      );
    });
  });

  describe('withWidgetDefinition', () => {
    const definitionTypeOf = (widget: Widget) => withWidgetDefinition(widget, (_widget, { type }) => type);

    beforeEach(() => {
      asMock(PluginStore.exports).mockReturnValue([
        textWidgetDefinition,
        testWidgetDefinition,
        defaultWidgetDefinition,
      ]);
    });

    it('passes the definition of a known widget type', () => {
      expect(definitionTypeOf(new TestWidget('widget-id'))).toBe(TestWidget.type);
    });

    it('passes the default definition for an unknown widget type', () => {
      expect(definitionTypeOf(new Widget('widget-id', 'unknown-type', {}))).toBe('default');
    });

    it('passes the definition of a known widget type for a widget which is not an instance of its registered class', () => {
      expect(definitionTypeOf(new Widget('widget-id', TestWidget.type, {}))).toBe(TestWidget.type);
    });

    it('passes the default definition when the widget type has no definition', () => {
      asMock(PluginStore.exports).mockReturnValue([textWidgetDefinition, defaultWidgetDefinition]);

      expect(definitionTypeOf(new TestWidget('widget-id'))).toBe('default');
    });
  });
});
