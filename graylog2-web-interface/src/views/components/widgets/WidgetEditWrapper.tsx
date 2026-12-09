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

import { withWidgetDefinition } from 'views/logic/Widgets';
import type WidgetConfig from 'views/logic/widgets/WidgetConfig';
import type { FieldTypeMappingsList } from 'views/logic/fieldtypes/types';
import type WidgetType from 'views/logic/widgets/Widget';

import EditWidgetFrame from './EditWidgetFrame';

type Props = {
  children: React.ReactElement;
  editing: boolean;
  fields: FieldTypeMappingsList;
  id: string;
  onCancelEdit: () => void;
  onSubmit: (newWidget: WidgetType, hasChanges: boolean) => Promise<void>;
  onWidgetConfigChange: (newWidgetConfig: WidgetConfig) => void;
  showQueryControls?: boolean;
  widget: WidgetType;
};

const WidgetEditWrapper = ({
  children,
  editing,
  fields,
  id,
  onCancelEdit,
  onSubmit,
  onWidgetConfigChange,
  widget,
  showQueryControls = undefined,
}: Props) => {
  if (!editing) {
    return children;
  }

  return withWidgetDefinition(widget, (typedWidget, { editComponent: EditComponent, hasEditSubmitButton }) => (
    <EditWidgetFrame
      onSubmit={onSubmit}
      onCancel={onCancelEdit}
      displaySubmitActions={!hasEditSubmitButton}
      showQueryControls={showQueryControls}>
      <EditComponent
        config={typedWidget.config}
        fields={fields}
        editing={editing}
        id={id}
        type={typedWidget.type}
        onCancel={onCancelEdit}
        onChange={onWidgetConfigChange}>
        {children}
      </EditComponent>
    </EditWidgetFrame>
  ));
};

export default WidgetEditWrapper;
