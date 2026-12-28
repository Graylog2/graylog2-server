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
import { useCallback } from 'react';

import type { WidgetActionType, WidgetMenuActionComponentProps } from 'views/components/widgets/Types';
import useViewsDispatch from 'views/stores/useViewsDispatch';
import { updateEmptyState } from 'views/logic/slices/widgetActions';

import EditEmptyStateButton from './EditEmptyStateButton';

const EditEmptyStateComponent = ({ widget }: WidgetMenuActionComponentProps) => {
  const dispatch = useViewsDispatch();
  const onSave = useCallback(
    (text: string | undefined) => dispatch(updateEmptyState(widget, text)),
    [dispatch, widget],
  );

  return <EditEmptyStateButton widget={widget} onSave={onSave} />;
};

const EditEmptyStateWidgetAction: WidgetActionType = {
  type: 'edit-empty-state',
  position: 'menu',
  component: EditEmptyStateComponent,
};

export default EditEmptyStateWidgetAction;
