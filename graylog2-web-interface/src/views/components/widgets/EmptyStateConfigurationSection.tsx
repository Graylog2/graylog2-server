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
import { useContext } from 'react';

import IfFeatureEnabled from 'components/features/IfFeatureEnabled';
import WidgetContext from 'views/components/contexts/WidgetContext';
import EmptyStateConfiguration from 'views/components/widgets/EmptyStateConfiguration';
import { EMPTY_STATE_EDITOR_FEATURE } from 'views/logic/widgets/emptyState';
import { widgetDefinition } from 'views/logic/Widgets';

// Renders the editor only when the feature is enabled and the widget type can detect an empty result.
const EmptyStateConfigurationSection = () => {
  const widget = useContext(WidgetContext);

  if (!widget || !widgetDefinition(widget.type).isEmptyResult) {
    return null;
  }

  return (
    <IfFeatureEnabled name={EMPTY_STATE_EDITOR_FEATURE}>
      <EmptyStateConfiguration />
    </IfFeatureEnabled>
  );
};

export default EmptyStateConfigurationSection;
