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

export const CELL_PADDING_HORIZONTAL = 8; // px, left/right cell padding
export const CELL_PADDING_VERTICAL = 6; // px, top/bottom cell padding
export const CELL_PADDING_HEADER = `${CELL_PADDING_HORIZONTAL}px ${CELL_PADDING_HORIZONTAL}px ${CELL_PADDING_VERTICAL}px ${CELL_PADDING_HORIZONTAL}px`;
export const DEFAULT_COL_WIDTH = 200; // px
// Widths in px for common column content. Use them for columns with a custom attribute name,
// e.g. a `hostname` column which is the title of the entity.
export const COLUMN_WIDTH = {
  title: 300,
  description: 350,
  reference: 200, // title of a related entity, e.g. a stream or index set
  tags: 200, // list of badges, e.g. tags or categories
  user: 150,
  date: 160,
  relativeTime: 140, // e.g. "a few seconds ago"
} as const;
export const MORE_ACTIONS_TITLE = 'More';
export const MORE_ACTIONS_HOVER_TITLE = 'More actions';

export const BULK_SELECT_COLUMN_WIDTH = 15 + CELL_PADDING_HORIZONTAL * 2; // px
export const BULK_SELECT_COL_ID = 'bulk-select';

// Fits the square xs icon button of the toggle (see BUTTON_HEIGHTS) plus the 1px border of the cell.
export const ROW_EXPAND_COLUMN_WIDTH = 24 + 1 + CELL_PADDING_HORIZONTAL * 2; // px
export const ROW_EXPAND_COL_ID = 'row-expand';

export const ACTIONS_COL_ID = 'actions';

export const RESIZE_HIT_AREA_OVERHANG = 7;

export const UTILITY_COLUMNS = new Set([ROW_EXPAND_COL_ID, BULK_SELECT_COL_ID, ACTIONS_COL_ID]);

export const ATTRIBUTE_STATUS = {
  show: 'show',
  hide: 'hide',
} as const;

export const TABLE_LAYOUT_DEFAULT_FILTERS_KEY_SPLITTER = ':';

// Class of the table's root element. The page content area finds the section with a table by it, to let that section
// fill the remaining height of the page.
export const ENTITY_DATA_TABLE_CLASS = 'entity-data-table';
