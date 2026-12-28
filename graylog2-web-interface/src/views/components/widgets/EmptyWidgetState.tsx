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
import { useCallback, useEffect, useRef } from 'react';
import styled, { css } from 'styled-components';

import { Markdown } from 'components/common';
import type Widget from 'views/logic/widgets/Widget';
import { resolveEmptyState } from 'views/logic/widgets/emptyState';
import MarkdownRenderTracker from 'components/common/markdown/MarkdownRenderTracker';
import RenderCompletionCallback from 'views/components/widgets/RenderCompletionCallback';
import useRenderCompletionCallback from 'views/components/widgets/useRenderCompletionCallback';

const Container = styled.div`
  position: relative;
  height: 100%;
  width: 100%;
  display: flex;
`;

// The widget as it looks without data, faded out so that the text on top stays readable.
const Dimmed = styled.div`
  flex: 1;
  min-width: 0;
  filter: grayscale(1);
  opacity: 0.3;
  pointer-events: none;
`;

const Overlay = styled.div(
  ({ theme }) => css`
    position: absolute;
    inset: 0;
    display: flex;
    padding: ${theme.spacings.xxs} ${theme.spacings.sm};
    overflow-y: auto;
    text-align: center;
  `,
);

// `margin: auto` centers the text while it fits and lets it scroll from the top once it does not.
// The text's own outer margins are dropped, so that they do not add to the height and cause a scroll bar.
const Content = styled.div`
  margin: auto;
  max-width: 100%;

  > :first-child {
    margin-top: 0;
  }

  > :last-child {
    margin-bottom: 0;
  }
`;

type Props = {
  widget: Widget;
  // The widget rendered without data, shown faded out below the text.
  children: React.ReactNode;
};

export const EmptyWidgetStateContent = ({ widget, children }: Props) => (
  <Container>
    <Dimmed aria-hidden="true" inert="on">
      {children}
    </Dimmed>
    <Overlay data-testid="empty-widget-state">
      <Content>
        <Markdown text={resolveEmptyState(widget)} />
      </Content>
    </Overlay>
  </Container>
);

// The faded widget is only a backdrop, so exports must not wait for it: some visualizations never report completion
// without data, and a not fully drawn backdrop is better than an export that never finishes.
const ignoreRenderCompletion = () => {};

const EmptyWidgetState = ({ widget, children }: Props) => {
  const onRenderComplete = useRenderCompletionCallback();
  const pending = useRef(0);
  const mounted = useRef(false);

  const reportIfDone = useCallback(() => {
    if (mounted.current && pending.current === 0) {
      onRenderComplete();
    }
  }, [onRenderComplete]);

  // The text can still be loading its configuration or drawing a diagram, exports have to wait for that.
  const trackMarkdownRender = useCallback(() => {
    let finished = false;
    pending.current += 1;

    return () => {
      if (!finished) {
        finished = true;
        pending.current -= 1;
        reportIfDone();
      }
    };
  }, [reportIfDone]);

  // Runs after the layout effects of the text, which have registered what it is waiting for by then.
  useEffect(() => {
    mounted.current = true;
    reportIfDone();
  }, [reportIfDone]);

  return (
    <MarkdownRenderTracker.Provider value={trackMarkdownRender}>
      <RenderCompletionCallback.Provider value={ignoreRenderCompletion}>
        <EmptyWidgetStateContent widget={widget}>{children}</EmptyWidgetStateContent>
      </RenderCompletionCallback.Provider>
    </MarkdownRenderTracker.Provider>
  );
};

export default EmptyWidgetState;
