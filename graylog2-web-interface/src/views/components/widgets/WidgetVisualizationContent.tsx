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

import type { WidgetResults } from 'views/types';
import { withWidgetDefinition } from 'views/logic/Widgets';
import type WidgetConfig from 'views/logic/widgets/WidgetConfig';
import type { FieldTypeMappingsList } from 'views/logic/fieldtypes/types';
import FullSizeContainer from 'views/components/aggregationbuilder/FullSizeContainer';
import type WidgetType from 'views/logic/widgets/Widget';

type Props = {
  id: string;
  widget: WidgetType;
  data: unknown;
  title: string;
  editing: boolean;
  queryId: string;
  fields: FieldTypeMappingsList;
  setLoadingState: (loading: boolean) => void;
  onToggleEdit: () => void;
  onWidgetConfigChange: (newWidgetConfig: WidgetConfig) => Promise<void>;
};

/** Renders the visualization of a widget with the given (transformed) result. */
const WidgetVisualizationContent = ({
  id,
  widget,
  data,
  title,
  editing,
  queryId,
  fields,
  setLoadingState,
  onToggleEdit,
  onWidgetConfigChange,
}: Props) => (
  <FullSizeContainer>
    {({ height, width }) =>
      withWidgetDefinition(widget, (typedWidget, { visualizationComponent: VisComponent }) => (
        <VisComponent
          config={typedWidget.config}
          data={data as WidgetResults}
          editing={editing}
          fields={fields}
          filter={typedWidget.filter}
          queryId={queryId}
          onConfigChange={onWidgetConfigChange}
          setLoadingState={setLoadingState}
          title={title}
          toggleEdit={onToggleEdit}
          type={typedWidget.type}
          id={id}
          height={height}
          width={width}
        />
      ))
    }
  </FullSizeContainer>
);

export default WidgetVisualizationContent;
