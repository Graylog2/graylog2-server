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
import type Widget from './Widget';

export const DEFAULT_EMPTY_STATE_MARKDOWN = `**No data found**

This widget returned no results for the query and selected time range.`;

export const EMPTY_STATE_EDITOR_FEATURE = 'widget_empty_state_editor';

// Must match `WidgetDTO.MAX_EMPTY_STATE_LENGTH` in the backend, both count UTF-16 code units.
export const EMPTY_STATE_MAX_LENGTH = 4000;

export const resolveEmptyState = (widget: Pick<Widget, 'emptyState'>): string =>
  widget.emptyState?.trim() ? widget.emptyState : DEFAULT_EMPTY_STATE_MARKDOWN;
