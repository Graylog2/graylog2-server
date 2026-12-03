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
import useIsKeyHeld from 'hooks/useIsKeyHeld';
import useHotkey from 'hooks/useHotkey';
import type { Options as HotkeyOptions } from 'contexts/HotkeysContext';
import useDragToScroll from 'components/common/media-preview/useDragToScroll';
import type { Anchor } from 'components/common/media-preview/zoom';
import {
  MAX_ZOOM,
  MIN_ZOOM,
  TEXT_SELECTOR,
  anchorAt,
  isOverText,
  resetZoom,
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

const cursorFor = ({
  dragging,
  canZoomIn,
  canZoomOutByShift,
}: {
  dragging: boolean;
  canZoomIn: boolean;
  canZoomOutByShift: boolean;
}) => {
  if (dragging) {
    return 'grabbing';
  }

  if (canZoomOutByShift) {
    return 'zoom-out';
  }

  return canZoomIn ? 'zoom-in' : 'grab';
};

const Viewport = styled.div<{ $cursor: string; $focusedByPointer: boolean }>(
  ({ theme, $cursor, $focusedByPointer }) => css`
    max-width: 85vw;
    max-height: 78vh;
    overflow: auto;
    padding: ${theme.spacings.md};
    text-align: center;
    cursor: ${$cursor};

    /* Instead of preventing the default on mouse down, which would also prevent the focus the arrow keys need. */
    user-select: none;

    ${TEXT_SELECTOR} {
      cursor: text;
      user-select: text;
    }

    /* Browsers show the focus ring after any key press, e.g. Shift to zoom out, even when focused by a click. */
    ${
      $focusedByPointer &&
      css`
        &:focus-visible {
          outline: none;
        }
      `
    }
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

// Keeps the browser's own zoom shortcuts working.
const HOTKEY_OPTIONS: HotkeyOptions = {
  ignoreModifiers: true,
  ignoreEventWhen: (event) => event.ctrlKey || event.metaKey || event.altKey,
};

type Props = React.PropsWithChildren<{
  onClose: () => void;
  actions?: React.ReactNode;
}>;

const ZoomableContent = ({ children = undefined, onClose, actions = undefined }: Props) => {
  const [zoom, setZoom] = useState(MIN_ZOOM);
  const viewportRef = useRef<HTMLDivElement>(null);
  const scaledRef = useRef<HTMLDivElement>(null);
  const anchor = useRef<Anchor>(undefined);
  const { width, height } = useElementDimensions(scaledRef, 0);
  const zoomed = zoom > MIN_ZOOM;
  const canZoomIn = zoom < MAX_ZOOM;
  const { dragging, dragHandlers } = useDragToScroll(viewportRef, zoomed);
  const [focusedByPointer, setFocusedByPointer] = useState(false);
  const cursor = cursorFor({ dragging, canZoomIn, canZoomOutByShift: useIsKeyHeld('Shift') && zoomed });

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

  useHotkey({
    scope: 'media-preview',
    actionKey: 'zoom-in',
    callback: () => changeZoom(zoomIn),
    options: HOTKEY_OPTIONS,
  });
  useHotkey({
    scope: 'media-preview',
    actionKey: 'zoom-out',
    callback: () => changeZoom(zoomOut),
    options: HOTKEY_OPTIONS,
  });
  useHotkey({
    scope: 'media-preview',
    actionKey: 'reset-zoom',
    callback: () => changeZoom(resetZoom),
    options: HOTKEY_OPTIONS,
  });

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

  const onClick = (event: React.MouseEvent) => {
    if (!isOverText(event.target)) {
      changeZoom(event.shiftKey ? zoomOut : zoomIn, event);
    }
  };

  return (
    <>
      <Toolbar>
        {actions}
        <IconButton
          name="zoom_out"
          title="Zoom out (-)"
          ariaLabel="Zoom out"
          disabled={!zoomed}
          onClick={() => changeZoom(zoomOut)}
        />
        <Button
          bsStyle="transparent"
          bsSize="xs"
          title="Reset zoom (0)"
          aria-label="Reset zoom"
          onClick={() => changeZoom(resetZoom)}>
          {`${Math.round(zoom * 100)}%`}
        </Button>
        <IconButton
          name="zoom_in"
          title="Zoom in (+)"
          ariaLabel="Zoom in"
          disabled={!canZoomIn}
          onClick={() => changeZoom(zoomIn)}
        />
        <IconButton name="close" title="Close preview" onClick={onClose} />
      </Toolbar>
      {/* Focusable, so the arrow keys scroll it. */}
      <Viewport
        ref={viewportRef}
        tabIndex={0}
        $cursor={cursor}
        $focusedByPointer={focusedByPointer}
        onPointerDownCapture={() => setFocusedByPointer(true)}
        onBlur={() => setFocusedByPointer(false)}
        onClick={onClick}
        {...dragHandlers}>
        <Sizer style={zoomed ? { width: width * zoom, height: height * zoom } : undefined}>
          <Scaled ref={scaledRef} style={{ transform: `scale(${zoom})` }}>
            {children}
          </Scaled>
        </Sizer>
      </Viewport>
    </>
  );
};

export default ZoomableContent;
