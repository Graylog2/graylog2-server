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
import Widget, { type WidgetState } from 'views/logic/widgets/Widget';

export type TestWidgetConfig = { [key: string]: unknown };

declare module 'views/logic/widgets/WidgetTypes' {
  interface WidgetTypes {
    'test-widget': TestWidgetConfig;
  }
}

export default class TestWidget extends Widget<'test-widget', TestWidgetConfig> {
  static type = 'test-widget' as const;

  constructor(id: string, config: TestWidgetConfig = {}, emptyState?: string) {
    super(
      id,
      TestWidget.type,
      config,
      undefined,
      undefined,
      undefined,
      undefined,
      undefined,
      undefined,
      undefined,
      undefined,
      emptyState,
    );
  }

  static fromJSON({ id, config, empty_state }: WidgetState) {
    return new TestWidget(id, config, empty_state);
  }

  toBuilder() {
    const { id, config, empty_state } = this._value;

    // eslint-disable-next-line @typescript-eslint/no-use-before-define
    return new TestWidgetBuilder(id, config, empty_state);
  }
}

class TestWidgetBuilder extends Widget.Builder {
  constructor(id: string, config: TestWidgetConfig, emptyState?: string) {
    super();
    this.id(id).config(config).emptyState(emptyState);
  }

  build() {
    const { id, config, empty_state } = this.value.toObject();

    return new TestWidget(id, config, empty_state);
  }
}

Widget.registerSubtype(TestWidget.type, TestWidget);
