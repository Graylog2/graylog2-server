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
import Pivot, { DateType, ValuesType } from 'views/logic/aggregationbuilder/Pivot';

import AggregationWidgetConfig from './AggregationWidgetConfig';
import Series from './Series';
import SortConfig from './SortConfig';

describe('AggregationWidgetConfig', () => {
  it('do not enable rollups if no column pivots are present (was default in the past)', () => {
    const config = AggregationWidgetConfig.builder().columnPivots([]).rollup(false).build();

    expect(config.rollup).toEqual(false);
  });

  it('filters sorts referencing nonpresent metrics', () => {
    const config = AggregationWidgetConfig.builder()
      .series([Series.forFunction('count()')])
      .sort([SortConfig.fromSeries(Series.forFunction('avg(field1)'))])
      .build();

    expect(config.sort).toEqual([]);
  });

  describe('isTimeline', () => {
    it('non-date row pivot fields are not timelines', () => {
      const config = AggregationWidgetConfig.builder()
        .rowPivots([Pivot.create(['action'], ValuesType)])
        .build();
      expect(config.isTimeline).toEqual(false);
    });
    it('supports default timestamp field', () => {
      const config = AggregationWidgetConfig.builder()
        .rowPivots([Pivot.create([TIMESTAMP_FIELD], DateType)])
        .build();
      expect(config.isTimeline).toEqual(true);
    });
    it('multiple timestamp fields are not a timeline', () => {
      const config = AggregationWidgetConfig.builder()
        .rowPivots([Pivot.create([TIMESTAMP_FIELD], DateType), Pivot.create([TIMESTAMP_FIELD], DateType)])
        .build();
      expect(config.isTimeline).toEqual(false);
    });
    it('supports alternative timestamp fields', () => {
      const config = AggregationWidgetConfig.builder()
        .rowPivots([Pivot.create(['@timestamp'], DateType)])
        .build();
      expect(config.isTimeline).toEqual(true);
    });
  });

  describe('equalsForSearch', () => {
    const configFor = (visualization: string, field = TIMESTAMP_FIELD) =>
      AggregationWidgetConfig.builder()
        .rowPivots([Pivot.create([field], DateType)])
        .visualization(visualization)
        .build();

    it('differs if only one of the visualizations shows the full time range', () => {
      expect(configFor('table').equalsForSearch(configFor('line'))).toBe(false);
      expect(configFor('line').equalsForSearch(configFor('table'))).toBe(false);
    });

    it('is equal if the visualization does not influence the search', () => {
      expect(configFor('area').equalsForSearch(configFor('line'))).toBe(true);
      expect(configFor('table').equalsForSearch(configFor('bar'))).toBe(true);
      expect(configFor('table', 'created_at').equalsForSearch(configFor('line', 'created_at'))).toBe(true);
    });
  });
});
