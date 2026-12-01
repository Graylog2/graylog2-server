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
import { useContext, useMemo } from 'react';

import type { WidgetResults } from 'views/types';
import { widgetDefinition } from 'views/logic/Widgets';
import type WidgetConfig from 'views/logic/widgets/WidgetConfig';
import AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import type { FieldTypeMappingsList } from 'views/logic/fieldtypes/types';
import useWidgetResults from 'views/components/useWidgetResults';
import FullSizeContainer from 'views/components/aggregationbuilder/FullSizeContainer';
import type WidgetType from 'views/logic/widgets/Widget';
import EmptyStatePreviewContext from 'views/components/contexts/EmptyStatePreviewContext';

import LoadingWidget from './LoadingWidget';
import ErrorWidget from './ErrorWidget';
import EmptyWidgetState, { Container as PreviewContainer, EmptyStateOverlay } from './EmptyWidgetState';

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
  const VisComponent = useMemo(() => widgetDefinition(widget.type).visualizationComponent, [widget.type]);
  const { error: errors, widgetData: data } = useWidgetResults(id);
  const { active: emptyStatePreviewActive } = useContext(EmptyStatePreviewContext);

  if (errors && errors.length > 0) {
    return <ErrorWidget errors={errors} />;
  }

  const visualization = widget.config instanceof AggregationWidgetConfig ? widget.config.visualization : undefined;

  // An aggregation without metrics or groupings renders its own prompt to configure it, even without results.
  const isUnconfiguredAggregation = widget.config instanceof AggregationWidgetConfig && widget.config.isEmpty;

  if (data && !isUnconfiguredAggregation && widgetDefinition(widget.type).isEmptyResult?.(data)) {
    return <EmptyWidgetState widget={widget} visualization={visualization} />;
  }

  const content = data ? (
    <FullSizeContainer>
      {({ height, width }) => (
        <VisComponent
          config={widget.config}
          data={data as WidgetResults}
          editing={editing}
          fields={fields}
          filter={widget.filter}
          queryId={queryId}
          onConfigChange={onWidgetConfigChange}
          setLoadingState={setLoadingState}
          title={title}
          toggleEdit={onToggleEdit}
          type={widget.type}
          id={id}
          height={height}
          width={width}
        />
      )}
    </FullSizeContainer>
  ) : (
    <LoadingWidget visualization={visualization} />
  );

  // While the empty state editor is open, the text is previewed on top of the widget.
  if (emptyStatePreviewActive && widget.emptyState?.trim()) {
    return (
      <PreviewContainer>
        {content}
        <EmptyStateOverlay text={widget.emptyState} backdrop />
      </PreviewContainer>
    );
  }

  return content;
};

export default WidgetVisualization;
