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

type DragStart = { clientX: number; clientY: number; scrollLeft: number; scrollTop: number };

// Moves the content of a scrolled element by dragging it with the mouse. Touch devices scroll natively.
const useDragToScroll = (scrollRef: React.RefObject<HTMLElement | null>, enabled: boolean) => {
  const start = useRef<DragStart>(undefined);
  const [dragging, setDragging] = useState(false);

  const onPointerDown = (event: React.PointerEvent<HTMLElement>) => {
    const element = scrollRef.current;

    if (!enabled || !element || event.pointerType !== 'mouse' || event.button !== 0 || isOverText(event.target)) {
      return;
    }

    event.preventDefault();
    event.currentTarget.setPointerCapture(event.pointerId);
    start.current = {
      clientX: event.clientX,
      clientY: event.clientY,
      scrollLeft: element.scrollLeft,
      scrollTop: element.scrollTop,
    };
    setDragging(true);
  };

  const onPointerMove = (event: React.PointerEvent<HTMLElement>) => {
    const element = scrollRef.current;

    if (element && start.current) {
      element.scrollLeft = start.current.scrollLeft - (event.clientX - start.current.clientX);
      element.scrollTop = start.current.scrollTop - (event.clientY - start.current.clientY);
    }
  };

  const onPointerUp = () => {
    start.current = undefined;
    setDragging(false);
  };

  return {
    dragging,
    dragHandlers: {
      onPointerDown,
      onPointerMove,
      onPointerUp,
      onPointerCancel: onPointerUp,
      // Images would otherwise start the browser's own drag and drop.
      onDragStart: (event: React.DragEvent) => event.preventDefault(),
    },
  };
};

export default useDragToScroll;
