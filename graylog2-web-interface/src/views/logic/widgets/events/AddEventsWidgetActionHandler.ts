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
import type { ViewsDispatch } from 'views/stores/useViewsDispatch';
import { addWidget } from 'views/logic/slices/widgetActions';
import type { CreatorProps } from 'views/components/sidebar/create/AddWidgetButton';
import type { GetState } from 'views/types';
import { selectView } from 'views/logic/slices/viewSelectors';
import defaultWidgetTimerange from 'views/logic/widgets/defaultWidgetTimerange';

import EventsWidgetConfig from './EventsWidgetConfig';
import EventsWidget from './EventsWidget';

export const CreateEventsWidget = ({ view }: CreatorProps) =>
  EventsWidget.builder()
    .newId()
    .timerange(defaultWidgetTimerange(view))
    .config(EventsWidgetConfig.createDefault())
    .build();

export default () => async (dispatch: ViewsDispatch, getState: GetState) =>
  dispatch(addWidget(CreateEventsWidget({ view: selectView(getState()) })));
