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
import useFeature from 'hooks/useFeature';
import usePermissions from 'hooks/usePermissions';
import { widgetDefinition } from 'views/logic/Widgets';
import { EMPTY_STATE_EDITOR_FEATURE } from 'views/logic/widgets/emptyState';
import type Widget from 'views/logic/widgets/Widget';

// Only administrators may edit the empty state, and only for widget types which can detect an empty result.
const useCanEditEmptyState = (widget: Widget) => {
  const featureEnabled = useFeature(EMPTY_STATE_EDITOR_FEATURE);
  const { isAdmin } = usePermissions();

  return featureEnabled && isAdmin && !!widgetDefinition(widget.type).isEmptyResult;
};

export default useCanEditEmptyState;
