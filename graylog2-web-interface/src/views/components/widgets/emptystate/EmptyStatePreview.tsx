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
import { useMemo } from 'react';

import { widgetDefinition } from 'views/logic/Widgets';
import type Widget from 'views/logic/widgets/Widget';
import useActiveQueryId from 'views/hooks/useActiveQueryId';
import useQueryFieldTypes from 'views/hooks/useQueryFieldTypes';
import { EmptyWidgetStateContent } from 'views/components/widgets/EmptyWidgetState';
import WidgetVisualizationContent from 'views/components/widgets/WidgetVisualizationContent';
import WidgetErrorBoundary from 'views/components/widgets/WidgetErrorBoundary';

const noop = () => {};

type Props = {
  widget: Widget;
};

/**
 * A copy of the widget with an empty result, as it looks when it has no data: the visualization of its type, faded out,
 * with the empty state text on top.
 */
const EmptyStatePreview = ({ widget }: Props) => {
  const fields = useQueryFieldTypes();
  const queryId = useActiveQueryId();
  const data = useMemo(() => widgetDefinition(widget.type).emptyResult?.(), [widget.type]);

  return (
    <EmptyWidgetStateContent widget={widget}>
      {data ? (
        <WidgetErrorBoundary>
          <WidgetVisualizationContent
            id={widget.id}
            widget={widget}
            data={data}
            title=""
            editing={false}
            queryId={queryId}
            fields={fields}
            setLoadingState={noop}
            onToggleEdit={noop}
            onWidgetConfigChange={async () => {}}
          />
        </WidgetErrorBoundary>
      ) : null}
    </EmptyWidgetStateContent>
  );
};

export default EmptyStatePreview;
