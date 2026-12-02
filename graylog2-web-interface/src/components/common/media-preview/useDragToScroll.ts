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
import type * as React from 'react';
import { useRef, useState } from 'react';

import { isOverText } from 'components/common/media-preview/zoom';

type DragStart = { clientX: number; clientY: number; scrollLeft: number; scrollTop: number; moved: boolean };

// Below this distance, pressing and releasing the mouse counts as a click.
const DRAG_THRESHOLD_PX = 4;

// Moves the content of a scrolled element by dragging it with the mouse. Touch devices scroll natively.
const useDragToScroll = (scrollRef: React.RefObject<HTMLElement | null>, enabled: boolean) => {
  const start = useRef<DragStart>(undefined);
  const endedDrag = useRef(false);
  const [dragging, setDragging] = useState(false);

  const onPointerDown = (event: React.PointerEvent<HTMLElement>) => {
    const element = scrollRef.current;

    if (!enabled || !element || event.pointerType !== 'mouse' || event.button !== 0 || isOverText(event.target)) {
      return;
    }

    event.preventDefault();
    // Preventing the default also prevents the focus a click gives, which the arrow keys need to scroll.
    event.currentTarget.focus({ preventScroll: true });
    event.currentTarget.setPointerCapture(event.pointerId);
    start.current = {
      clientX: event.clientX,
      clientY: event.clientY,
      scrollLeft: element.scrollLeft,
      scrollTop: element.scrollTop,
      moved: false,
    };
  };

  const onPointerMove = (event: React.PointerEvent<HTMLElement>) => {
    const element = scrollRef.current;
    const drag = start.current;

    if (!element || !drag) {
      return;
    }

    const left = event.clientX - drag.clientX;
    const top = event.clientY - drag.clientY;

    if (!drag.moved && Math.hypot(left, top) < DRAG_THRESHOLD_PX) {
      return;
    }

    drag.moved = true;
    setDragging(true);
    element.scrollLeft = drag.scrollLeft - left;
    element.scrollTop = drag.scrollTop - top;
  };

  const onPointerUp = () => {
    endedDrag.current = start.current?.moved ?? false;
    start.current = undefined;
    setDragging(false);
  };

  // The click at the end of a drag would otherwise reach the click handlers of the element.
  const onClickCapture = (event: React.MouseEvent) => {
    if (endedDrag.current) {
      endedDrag.current = false;
      event.stopPropagation();
    }
  };

  return {
    dragging,
    dragHandlers: {
      onPointerDown,
      onPointerMove,
      onPointerUp,
      onPointerCancel: onPointerUp,
      onClickCapture,
      // Images would otherwise start the browser's own drag and drop.
      onDragStart: (event: React.DragEvent) => event.preventDefault(),
    },
  };
};

export default useDragToScroll;
