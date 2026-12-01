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
import styled, { css } from 'styled-components';

import { Markdown } from 'components/common';
import type Widget from 'views/logic/widgets/Widget';
import EmptyStatePreviewContext from 'views/components/contexts/EmptyStatePreviewContext';
import { resolveEmptyState } from 'views/logic/widgets/emptyState';
import WidgetContentSkeleton from 'views/components/widgets/WidgetContentSkeleton';
import useReportRenderComplete from 'views/components/widgets/useReportRenderComplete';

export const Container = styled.div`
  position: relative;
  height: 100%;
  width: 100%;
  display: flex;
`;

const Overlay = styled.div<{ $backdrop: boolean }>(
  ({ theme, $backdrop }) => css`
    position: absolute;
    inset: 0;
    display: flex;
    padding: ${theme.spacings.sm};
    overflow-y: auto;
    text-align: center;
    z-index: 1;
    ${$backdrop ? `background-color: color-mix(in srgb, ${theme.colors.global.contentBackground} 85%, transparent);` : ''}
  `,
);

// `margin: auto` centers the text while it fits and lets it scroll from the top once it does not.
const Content = styled.div`
  margin: auto;
  max-width: 100%;
`;

type OverlayProps = {
  text: string;
  // Dims the content below, used when the overlay is shown on top of a visualization.
  backdrop?: boolean;
};

export const EmptyStateOverlay = ({ text, backdrop = false }: OverlayProps) => (
  <Overlay data-testid="empty-widget-state" $backdrop={backdrop}>
    <Content>
      <Markdown text={text} />
    </Content>
  </Overlay>
);

type Props = {
  widget: Widget;
  visualization?: string;
};

const EmptyWidgetState = ({ widget, visualization = undefined }: Props) => {
  // Exports wait for every widget to render, including those without data.
  useReportRenderComplete();
  // While the empty state is edited, the draft replaces the saved text, a blank draft shows the default.
  const { text: previewText } = useContext(EmptyStatePreviewContext);
  const text = previewText === undefined ? resolveEmptyState(widget) : resolveEmptyState({ emptyState: previewText });

  return (
    <Container>
      <WidgetContentSkeleton visualization={visualization} static />
      <EmptyStateOverlay text={text} />
    </Container>
  );
};

export default EmptyWidgetState;
