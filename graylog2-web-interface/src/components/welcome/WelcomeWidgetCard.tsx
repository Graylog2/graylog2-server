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

import StandaloneWidgetCard from 'views/components/standalone/StandaloneWidgetCard';
import { ReplaySearchButtonComponent } from 'views/components/widgets/ReplaySearchButton';
import EditEmptyStateButton from 'views/components/widgets/emptystate/EditEmptyStateButton';
import type Widget from 'views/logic/widgets/Widget';

import useWelcomePageConfig from './hooks/useWelcomePageConfig';

type Props = {
  widget: Widget;
  title: string;
  className?: string;
};

/**
 * Shows a read-only widget of the welcome page. Administrators can change the text it shows when it has no results,
 * it is stored in the welcome page configuration by the title of the widget.
 */
const WelcomeWidgetCard = ({ widget, title, className = undefined }: Props) => {
  const { emptyStates, setEmptyState } = useWelcomePageConfig();
  const configuredText = emptyStates?.[title];
  const emptyState = configuredText?.trim() ? configuredText : undefined;

  return (
    <StandaloneWidgetCard
      widgetId={widget.id}
      className={className}
      emptyState={emptyState}
      actions={
        <>
          {widget.context && <ReplaySearchButtonComponent searchLink={widget.context} />}
          <EditEmptyStateButton
            widget={emptyState ? widget.withEmptyState(emptyState) : widget}
            onSave={(text) => setEmptyState(title, text)}
          />
        </>
      }
    />
  );
};

export default WelcomeWidgetCard;
