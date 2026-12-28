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
import AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import Pivot, { DateType } from 'views/logic/aggregationbuilder/Pivot';

import isTimestampChart from './isTimestampChart';

const config = (...pivots: Array<Pivot>) => AggregationWidgetConfig.builder().rowPivots(pivots).build();
const timeConfig = { interval: { type: 'auto', scaling: 1 } } as const;

describe('isTimestampChart', () => {
  it('is false for a time grouping over several fields', () => {
    expect(isTimestampChart(config(Pivot.create(['timestamp', 'created_at'], DateType, timeConfig)))).toBe(false);
  });
});
