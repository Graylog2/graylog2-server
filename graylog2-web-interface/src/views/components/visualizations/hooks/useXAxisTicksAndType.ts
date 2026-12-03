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
import flatMap from 'lodash/flatMap';
import compact from 'lodash/compact';
import uniq from 'lodash/uniq';
import type { LayoutAxis } from 'plotly.js';

import useMapKeys from 'views/components/visualizations/useMapKeys';
import type AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import type { ChartDefinition } from 'views/components/visualizations/ChartData';
import { humanSeparator } from 'views/Constants';
import { splitCompositeKey } from 'views/logic/compositeKey';
import { compareValueKeys, showsValuesAscending } from 'views/components/visualizations/utils/ascendingValues';
import useQueryFieldTypes from 'views/hooks/useQueryFieldTypes';

// The axis type follows the pivot type. Left unset, Plotly guesses it from the values,
// e.g. a number line for ports, which squeezes the bars into hairlines.
const useXAxisTicksAndType = (
  config: AggregationWidgetConfig,
  chartData: Array<ChartDefinition>,
): Partial<LayoutAxis> => {
  const mapKeys = useMapKeys();
  const fieldTypes = useQueryFieldTypes();

  if (config.isTimeline) return { type: 'date' };
  const tickvals = compact(flatMap(chartData, 'x'));
  const rowPivotFields = config?.rowPivots?.flatMap((pivot) => pivot.fields) ?? [];

  return {
    tickvals,
    ticktext: tickvals.map((label) =>
      splitCompositeKey(label)
        .map((l, i) => mapKeys(l, rowPivotFields[i]))
        .join(humanSeparator),
    ),
    type: 'category',
    // Also orders values that only a later trace has, which Plotly would otherwise append at the end.
    ...(showsValuesAscending(config, fieldTypes)
      ? { categoryorder: 'array', categoryarray: uniq(tickvals).sort(compareValueKeys) }
      : {}),
  };
};

export default useXAxisTicksAndType;
