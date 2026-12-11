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
import usePluginEntities from 'hooks/usePluginEntities';
import { isWidgetMenuAction } from 'views/components/widgets/Types';
import type Widget from 'views/logic/widgets/Widget';

const useWidgetExportActionComponent = (widget: Widget) => {
  const exportActions = usePluginEntities('views.widgets.exportAction');
  // Conditions are hooks, so every condition is called on every render.
  // eslint-disable-next-line react-hooks/rules-of-hooks
  const conditions = exportActions.map(({ useCondition }) => useCondition());

  return exportActions
    .filter(
      ({ action }, index) =>
        conditions[index] && action && (typeof action.isHidden !== 'function' || !action.isHidden(widget)),
    )
    .map(({ action }) => action)
    .find(isWidgetMenuAction)?.component;
};

export default useWidgetExportActionComponent;
