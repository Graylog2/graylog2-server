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
import capitalize from 'lodash/capitalize';

import { withWidgetDefinition } from 'views/logic/Widgets';
import type Widget from 'views/logic/widgets/Widget';

const defaultTitleGenerator = ({ type }: { type: string }) =>
  `Untitled ${type.replace('_', ' ').split(' ').map(capitalize).join(' ')}`;

const defaultTitle = (widget: Widget) =>
  withWidgetDefinition(widget, (typedWidget, { titleGenerator }) =>
    titleGenerator ? titleGenerator(typedWidget) : defaultTitleGenerator(typedWidget),
  );

export default defaultTitle;
