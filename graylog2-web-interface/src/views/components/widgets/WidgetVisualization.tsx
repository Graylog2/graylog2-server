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
import * as React from 'react';

import { widgetDefinition } from 'views/logic/Widgets';
import type WidgetConfig from 'views/logic/widgets/WidgetConfig';
import AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import type { FieldTypeMappingsList } from 'views/logic/fieldtypes/types';
import useWidgetResults from 'views/components/useWidgetResults';
import type WidgetType from 'views/logic/widgets/Widget';

import LoadingWidget from './LoadingWidget';
import ErrorWidget from './ErrorWidget';
import EmptyWidgetState from './EmptyWidgetState';
import WidgetVisualizationContent from './WidgetVisualizationContent';
import skeletonVisualization from './skeletonVisualization';

type Props = {
  id: string;
  widget: WidgetType;
  title: string;
  editing: boolean;
  queryId: string;
  fields: FieldTypeMappingsList;
  setLoadingState: (loading: boolean) => void;
  onToggleEdit: () => void;
  onWidgetConfigChange: (newWidgetConfig: WidgetConfig) => Promise<void>;
};

const WidgetVisualization = ({
  title,
  id,
  widget,
  fields,
  queryId,
  editing,
  setLoadingState,
  onToggleEdit,
  onWidgetConfigChange,
}: Props) => {
  const { error: errors, widgetData: data } = useWidgetResults(id);

  if (errors && errors.length > 0) {
    return <ErrorWidget errors={errors} />;
  }

  const visualization = skeletonVisualization(widget);

  // An aggregation without metrics or groupings renders its own prompt to configure it, even without results.
  const isUnconfiguredAggregation = widget.config instanceof AggregationWidgetConfig && widget.config.isEmpty;

  if (data) {
    const content = (
      <WidgetVisualizationContent
        id={id}
        widget={widget}
        data={data}
        title={title}
        editing={editing}
        queryId={queryId}
        fields={fields}
        setLoadingState={setLoadingState}
        onToggleEdit={onToggleEdit}
        onWidgetConfigChange={onWidgetConfigChange}
      />
    );

    if (!isUnconfiguredAggregation && widgetDefinition(widget.type).isEmptyResult?.(data)) {
      return <EmptyWidgetState widget={widget}>{content}</EmptyWidgetState>;
    }

    return content;
  }

  return <LoadingWidget visualization={visualization} />;
};

export default WidgetVisualization;
