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
import { renderHook } from 'wrappedTestingLibrary/hooks';

import AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import Pivot from 'views/logic/aggregationbuilder/Pivot';
import Series from 'views/logic/aggregationbuilder/Series';
import useXAxisTicksAndType from 'views/components/visualizations/hooks/useXAxisTicksAndType';
import TestFieldTypesContextProvider from 'views/components/contexts/TestFieldTypesContextProvider';

const configFor = (rowPivot: Pivot) =>
  AggregationWidgetConfig.builder()
    .visualization('bar')
    .rowPivots([rowPivot])
    .series([Series.forFunction('count()')])
    .build();

describe('useXAxisTicksAndType', () => {
  it('uses a category axis for values of a numeric field', () => {
    const chartData = [
      { type: 'bar', name: 'count()', originalName: 'count()', x: ['3389', '22', '62871'], y: [1050, 6, 1] },
    ];
    const { result } = renderHook(() => useXAxisTicksAndType(configFor(Pivot.createValues(['dst_port'])), chartData), {
      wrapper: TestFieldTypesContextProvider,
    });

    expect(result.current).toEqual({
      type: 'category',
      tickvals: ['3389', '22', '62871'],
      ticktext: ['3389', '22', '62871'],
    });
  });

  it('uses a date axis for timelines', () => {
    const chartData = [
      { type: 'bar', name: 'count()', originalName: 'count()', x: ['2026-11-27T09:00:00.000Z'], y: [5] },
    ];
    const { result } = renderHook(() =>
      useXAxisTicksAndType(configFor(Pivot.create(['timestamp'], 'time')), chartData),
      { wrapper: TestFieldTypesContextProvider },
    );

    expect(result.current).toEqual({ type: 'date' });
  });
});
