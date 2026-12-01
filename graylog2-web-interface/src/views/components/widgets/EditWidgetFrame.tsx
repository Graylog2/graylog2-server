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
import { useContext, useMemo, useState } from 'react';
import styled from 'styled-components';

import Spinner from 'components/common/Spinner';
import WidgetContext from 'views/components/contexts/WidgetContext';
import QueryEditModeContext from 'views/components/contexts/QueryEditModeContext';
import SaveOrCancelButtons from 'views/components/widgets/SaveOrCancelButtons';
import WidgetEditApplyAllChangesProvider from 'views/components/contexts/WidgetEditApplyAllChangesProvider';
import type Widget from 'views/logic/widgets/Widget';
import AggregationWidget from 'views/logic/aggregationbuilder/AggregationWidget';
import EmptyStateConfigurationSection from 'views/components/widgets/EmptyStateConfigurationSection';
import EmptyStatePreviewContext from 'views/components/contexts/EmptyStatePreviewContext';

import WidgetQueryControls from '../WidgetQueryControls';
import WidgetOverrideElements from '../WidgetOverrideElements';
import DisableSubmissionStateProvider from '../contexts/DisableSubmissionStateProvider';

const Container = styled.div`
  display: flex;
  flex-direction: column;
  height: 100%;
  flex: 1;
  overflow: hidden;
`;

const QueryControls = styled.div`
  margin-bottom: 10px;
`;

const Visualization = styled.div`
  display: flex;
  flex: 1;
  overflow: hidden;
`;

type Props = {
  children: React.ReactNode;
  displaySubmitActions?: boolean;
  onCancel: () => void;
  showQueryControls?: boolean;
  onSubmit: (newWidget: Widget, hasChanges: boolean) => Promise<void>;
  containerComponent?: React.ComponentType<React.PropsWithChildren>;
};

const EditWidgetFrame = ({
  children,
  onCancel,
  onSubmit,
  displaySubmitActions = true,
  showQueryControls = true,
  containerComponent: ContainerComponent = WidgetOverrideElements,
}: Props) => {
  const widget = useContext(WidgetContext);
  const [emptyStatePreviewActive, setEmptyStatePreviewActive] = useState(false);
  const emptyStatePreview = useMemo(
    () => ({ active: emptyStatePreviewActive, setActive: setEmptyStatePreviewActive }),
    [emptyStatePreviewActive],
  );

  if (!widget) {
    return <Spinner text="Loading widget ..." />;
  }

  return (
    <WidgetEditApplyAllChangesProvider widget={widget} onSubmit={onSubmit}>
      <EmptyStatePreviewContext.Provider value={emptyStatePreview}>
        <DisableSubmissionStateProvider>
          <Container>
            {showQueryControls && !widget.returnsAllRecords && (
              <QueryControls>
                <QueryEditModeContext.Provider value="widget">
                  <WidgetQueryControls />
                </QueryEditModeContext.Provider>
              </QueryControls>
            )}
            {/* The aggregation wizard shows the section itself, below the visualization configuration. */}
            {widget.type !== AggregationWidget.type && <EmptyStateConfigurationSection />}
            <Visualization role="presentation">
              <ContainerComponent>{children}</ContainerComponent>
            </Visualization>
            {displaySubmitActions && (
              <div>
                <SaveOrCancelButtons onCancel={onCancel} />
              </div>
            )}
          </Container>
        </DisableSubmissionStateProvider>
      </EmptyStatePreviewContext.Provider>
    </WidgetEditApplyAllChangesProvider>
  );
};

export default EditWidgetFrame;
