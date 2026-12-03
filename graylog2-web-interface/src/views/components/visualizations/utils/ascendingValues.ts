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
import { compare } from 'logic/DefaultCompare';
import type AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import type { Rows } from 'views/logic/searchtypes/pivot/PivotHandler';
import { createCompositeKey } from 'views/logic/compositeKey';
import type { FieldTypeMappingsList } from 'views/logic/fieldtypes/types';
import fieldTypeFor from 'views/logic/fieldtypes/FieldTypeFor';

// Lines read from left to right, so without a sort these charts show numeric values in ascending order.
// Bar charts and text fields keep the result order, most frequent first.
const ASCENDING_VISUALIZATIONS = ['line', 'area', 'scatter'];

export const showsValuesAscending = (config: AggregationWidgetConfig, fieldTypes: FieldTypeMappingsList) =>
  !config.isTimeline &&
  config.sort.length === 0 &&
  ASCENDING_VISUALIZATIONS.includes(config.visualization) &&
  config.rowPivots.flatMap((pivot) => pivot.fields).every((field) => fieldTypeFor(field, fieldTypes).isNumeric());

export const compareValueKeys = compare({ numeric: true });

export const sortRowsByKey = (rows: Rows) =>
  [...rows].sort((row1, row2) => compareValueKeys(createCompositeKey(row1.key), createCompositeKey(row2.key)));
