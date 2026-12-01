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
import { useEffect, useLayoutEffect, useRef, useState } from 'react';
import styled, { css } from 'styled-components';

import { Button } from 'components/bootstrap';
import IconButton from 'components/common/IconButton';
import useElementDimensions from 'hooks/useElementDimensions';
import type { Anchor } from 'components/common/media-preview/zoom';
import {
  ZOOM_LEVELS,
  anchorAt,
  scrollPositionFor,
  zoomByWheel,
  zoomIn,
  zoomOut,
} from 'components/common/media-preview/zoom';

const Toolbar = styled.div(
  ({ theme }) => css`
    display: flex;
    justify-content: flex-end;
    align-items: center;
    gap: ${theme.spacings.xxs};
    padding: ${theme.spacings.xs} ${theme.spacings.xs} 0;
  `,
);

const Viewport = styled.div(
  ({ theme }) => css`
    max-width: 85vw;
    max-height: 78vh;
    overflow: auto;
    padding: ${theme.spacings.md};
    text-align: center;
  `,
);

// Takes the zoomed size, so the viewport grows and scrolls with it.
const Sizer = styled.div`
  display: inline-block;
  vertical-align: top;
`;

const Scaled = styled.div`
  width: max-content;
  transform-origin: 0 0;
`;

const KEY_ACTIONS: Record<string, (zoom: number) => number> = {
  '+': zoomIn,
  '=': zoomIn,
  '-': zoomOut,
  '0': () => ZOOM_LEVELS[0],
};

type Props = React.PropsWithChildren<{
  onClose: () => void;
}>;

const ZoomableContent = ({ children = undefined, onClose }: Props) => {
  const [zoom, setZoom] = useState(ZOOM_LEVELS[0]);
  const viewportRef = useRef<HTMLDivElement>(null);
  const scaledRef = useRef<HTMLDivElement>(null);
  const anchor = useRef<Anchor>(undefined);
  const { width, height } = useElementDimensions(scaledRef, 0);

  const changeZoom = (next: (current: number) => number, point?: { clientX: number; clientY: number }) => {
    if (viewportRef.current) {
      anchor.current = anchorAt(viewportRef.current, point);
    }

    setZoom(next);
  };

  // Zooming keeps the point under the cursor, or the middle of the viewport, in place.
  useLayoutEffect(() => {
    const viewport = viewportRef.current;

    if (viewport && anchor.current) {
      const { scrollLeft, scrollTop } = scrollPositionFor(viewport, anchor.current);
      viewport.scrollLeft = scrollLeft;
      viewport.scrollTop = scrollTop;
    }
  }, [zoom]);

  // Without modifiers, so the browser's own zoom shortcuts keep working.
  useEffect(() => {
    const onKeyDown = (event: KeyboardEvent) => {
      const action = KEY_ACTIONS[event.key];

      if (action && !event.ctrlKey && !event.metaKey && !event.altKey) {
        event.preventDefault();
        changeZoom(action);
      }
    };

    document.addEventListener('keydown', onKeyDown);

    return () => document.removeEventListener('keydown', onKeyDown);
  }, []);

  // Trackpad pinches arrive as wheel events with the ctrl key. React's wheel listener is passive and can't prevent
  // the browser from zooming the page.
  useEffect(() => {
    const viewport = viewportRef.current;
    const onWheel = (event: WheelEvent) => {
      if (event.ctrlKey || event.metaKey) {
        event.preventDefault();
        changeZoom((current) => zoomByWheel(current, event), event);
      }
    };

    viewport?.addEventListener('wheel', onWheel, { passive: false });

    return () => viewport?.removeEventListener('wheel', onWheel);
  }, []);

  return (
    <>
      <Toolbar>
        <IconButton
          name="zoom_out"
          title="Zoom out (-)"
          ariaLabel="Zoom out"
          disabled={zoom === ZOOM_LEVELS[0]}
          onClick={() => changeZoom(zoomOut)}
        />
        <Button
          bsStyle="transparent"
          bsSize="xs"
          title="Reset zoom (0)"
          aria-label="Reset zoom"
          onClick={() => changeZoom(KEY_ACTIONS['0'])}>
          {`${Math.round(zoom * 100)}%`}
        </Button>
        <IconButton
          name="zoom_in"
          title="Zoom in (+)"
          ariaLabel="Zoom in"
          disabled={zoom === ZOOM_LEVELS[ZOOM_LEVELS.length - 1]}
          onClick={() => changeZoom(zoomIn)}
        />
        <IconButton name="close" title="Close preview" onClick={onClose} />
      </Toolbar>
      <Viewport ref={viewportRef}>
        <Sizer style={zoom === 1 ? undefined : { width: width * zoom, height: height * zoom }}>
          <Scaled ref={scaledRef} style={{ transform: `scale(${zoom})` }}>
            {children}
          </Scaled>
        </Sizer>
      </Viewport>
    </>
  );
};

export default ZoomableContent;
