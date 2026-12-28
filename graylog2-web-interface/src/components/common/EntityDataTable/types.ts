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
import type * as React from 'react';

import type { Attribute, Sort } from 'stores/PaginationTypes';
import type { ATTRIBUTE_STATUS } from 'components/common/EntityDataTable/Constants';
import type { UrlQueryFilters } from 'components/common/EntityFilters/types';

export type EntityBase = {
  id: string;
};

export type ColumnSchema = {
  anyPermissions?: boolean;
  // Indicates that a column does not exist as an attribute in table data
  isDerived?: boolean;
} & Pick<
  Attribute,
  | 'id'
  | 'title'
  | 'type'
  | 'sortable'
  | 'hidden'
  | 'permissions'
  | 'sliceable'
  | 'slice_sort_options'
  | 'slice_sort_default'
>;

export type ColumnRenderer<Entity extends EntityBase, Meta = unknown> = {
  // Method syntax: `value` is looked up by column id, so renderers may declare its type.
  renderCell?(value: unknown, entity: Entity, meta: Meta, additionalInfo?: unknown): React.ReactNode;
  renderHeader?: (title: string) => React.ReactNode;
  // Applies to the cell and the header. See docs/stories/Patterns/Tables.mdx.
  textAlign?: string;
  // Width in px, or `matchHeader` to use the rendered header width. A px value smaller than the header width
  // will be increased to the header width.
  staticWidth?: number | 'matchHeader';
};

export type ColumnRenderersByAttribute<Entity extends EntityBase, Meta = unknown> = {
  [attributeId: string]: ColumnRenderer<Entity, Meta>;
};

export type ColumnRenderers<Entity extends EntityBase, Meta = unknown> = {
  attributes?: ColumnRenderersByAttribute<Entity, Meta>;
  types?: { [type: string]: ColumnRenderer<Entity, Meta> };
};

export type ColumnPreferences = {
  [attributeId: string]: {
    status: (typeof ATTRIBUTE_STATUS)[keyof typeof ATTRIBUTE_STATUS];
    width?: number; // px
  };
};

export type SlicingPreferences = {
  sliceColumn: string;
  sortBy: string;
  order: 'asc' | 'desc';
  readOnly?: boolean;
};

export type SlicingPreferencesJSON = {
  slice_column: string;
  sort_by: string;
  order: 'asc' | 'desc';
  read_only?: boolean;
};

export type TableLayoutPreferences<T = { [key: string]: unknown }> = {
  attributes?: ColumnPreferences;
  sort?: Sort;
  perPage?: number;
  order?: Array<string>;
  slicing?: SlicingPreferences | null;
  customPreferences?: T;
  defaultFilters?: UrlQueryFilters;
};

export type TableLayoutDefaultFiltersJSON = Array<string>;

export type TableLayoutPreferencesJSON<T = { [key: string]: unknown }> = {
  attributes?: ColumnPreferences;
  sort?: {
    field: string;
    order: 'asc' | 'desc';
  };
  per_page?: number;
  slicing?: SlicingPreferencesJSON | null;
  custom_preferences?: T;
  order?: Array<string>;
  filters?: TableLayoutDefaultFiltersJSON;
};

export type ExpandedSectionRenderer<Entity> = {
  title: string;
  content: (entity: Entity) => React.ReactNode;
  actions?: (entity: Entity) => React.ReactNode;
  disableHeader?: boolean;
  // Offers this section only while the given attribute column is visible.
  requiredVisibleColumn?: string;
  // Hides the section for entities it doesn't apply to, e.g. stream rules for the default stream.
  isAvailable?: (entity: Entity) => boolean;
};

export type ExpandedSectionRenderers<Entity> = {
  [sectionName: string]: ExpandedSectionRenderer<Entity>;
};

export type RowOverride<Entity extends EntityBase> = (entity: Entity) => React.ReactNode;

export type DefaultLayout = {
  entityTableId: string;
  layoutVariant?: string;
  defaultSort: Sort;
  defaultSlicing?: SlicingPreferences;
  defaultDisplayedAttributes: Array<string>;
  defaultPageSize: number;
  defaultColumnOrder: Array<string>;
};

export type ColumnMetaContext<Entity extends EntityBase> =
  | {
      columnRenderer?: ColumnRenderer<Entity>;
      enableColumnOrdering?: boolean;
      enableSlicing?: boolean;
      hideCellPadding?: boolean;
      label?: string;
    }
  | undefined;
