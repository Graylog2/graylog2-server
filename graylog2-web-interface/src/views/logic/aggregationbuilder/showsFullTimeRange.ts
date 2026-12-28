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
import { TIMESTAMP_FIELD } from 'views/Constants';
import type Pivot from 'views/logic/aggregationbuilder/Pivot';
import { DateType } from 'views/logic/aggregationbuilder/Pivot';

type Config = {
  visualization: string;
  rowPivots: Array<Pivot>;
  columnPivots: Array<Pivot>;
};

const HEATMAP = 'heatmap';
// Bar charts do not need it, an empty bar is not visible. Must match `WidgetEntity` in the backend.
const FULL_TIME_RANGE_VISUALIZATIONS = ['area', HEATMAP, 'line', 'scatter'];

const isTimestampAxis = (pivots: Array<Pivot>) =>
  pivots.length === 1 &&
  pivots[0].type === DateType &&
  pivots[0].fields.length === 1 &&
  pivots[0].fields[0] === TIMESTAMP_FIELD;

// Defines for which groupings the full time range of the search is shown, even if there are no messages in parts of it.
const showsFullTimeRange = ({ visualization, rowPivots, columnPivots }: Config) => ({
  row: FULL_TIME_RANGE_VISUALIZATIONS.includes(visualization) && isTimestampAxis(rowPivots),
  // In all other charts, every column is a series instead of a part of the axis.
  column: visualization === HEATMAP && isTimestampAxis(columnPivots),
});

export default showsFullTimeRange;
