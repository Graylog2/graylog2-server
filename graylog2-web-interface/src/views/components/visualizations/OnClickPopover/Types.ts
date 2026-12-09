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

import type { PlotDatum, ScatterData, Datum, Color } from 'plotly.js';
import type React from 'react';

import type AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import type { ValuePath } from 'views/logic/valueactions/ValueActionHandler';

export type ValueGroupItem = { field: string; value: Datum; text: string; traceColor: string | number };

export type ExtraPlotData = {
  fullData: Partial<ScatterData>;
  data: Partial<ScatterData> & {
    originalName: string;
    originalLabels: Array<string>;
    marker: {
      colors: Color;
    };
  };
  value: Datum;
  percent: number;
  z: Datum;
};
export type ClickPoint = Omit<PlotDatum, 'data'> & ExtraPlotData;
export type RelativeCoordinates = { x: number; y: number };
export type FieldData = {
  field: string;
  value: Datum;
  contexts: { valuePath: ValuePath; valuePathOperator?: 'AND' | 'OR' | 'EDGE' } | null;
};

export type OnClickPopoverDropdownProps = {
  clickPoint: ClickPoint;
  config: AggregationWidgetConfig;
  setFieldData: React.Dispatch<React.SetStateAction<FieldData>>;
  showBackButton?: boolean;
  setStep: React.Dispatch<React.SetStateAction<Step>>;
};

export type OnClickPopoverDropdown = React.ComponentType<OnClickPopoverDropdownProps>;

export type ValueGroups = {
  metricValue?: ValueGroupItem;
  rowPivotValues?: Array<ValueGroupItem>;
  columnPivotValues?: Array<ValueGroupItem>;
};

export type ValueGroupsProps = ValueGroups & { setFieldData: React.Dispatch<React.SetStateAction<FieldData>> };
export type Step = 'traces' | 'values' | 'actions';
