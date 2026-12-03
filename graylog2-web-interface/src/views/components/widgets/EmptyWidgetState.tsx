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
import styled, { css } from 'styled-components';

import { Markdown } from 'components/common';
import type Widget from 'views/logic/widgets/Widget';
import { resolveEmptyState } from 'views/logic/widgets/emptyState';
import WidgetContentSkeleton from 'views/components/widgets/WidgetContentSkeleton';
import useReportRenderComplete from 'views/components/widgets/useReportRenderComplete';

const Container = styled.div`
  position: relative;
  height: 100%;
  width: 100%;
  display: flex;
`;

const Overlay = styled.div(
  ({ theme }) => css`
    position: absolute;
    inset: 0;
    display: flex;
    padding: ${theme.spacings.sm};
    overflow-y: auto;
    text-align: center;
  `,
);

// `margin: auto` centers the text while it fits and lets it scroll from the top once it does not.
const Content = styled.div`
  margin: auto;
  max-width: 100%;
`;

type Props = {
  widget: Widget;
  visualization?: string;
};

// The skeleton of the visualization with the empty state text on top of it.
export const EmptyWidgetStateContent = ({ widget, visualization = undefined }: Props) => (
  <Container>
    <WidgetContentSkeleton visualization={visualization} static />
    <Overlay data-testid="empty-widget-state">
      <Content>
        <Markdown text={resolveEmptyState(widget)} />
      </Content>
    </Overlay>
  </Container>
);

const EmptyWidgetState = ({ widget, visualization = undefined }: Props) => {
  // Exports wait for every widget to render, including those without data.
  useReportRenderComplete();

  return <EmptyWidgetStateContent widget={widget} visualization={visualization} />;
};

export default EmptyWidgetState;
