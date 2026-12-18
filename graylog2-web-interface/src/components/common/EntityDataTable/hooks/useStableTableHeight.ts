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
import { useEffect, useLayoutEffect, useRef } from 'react';
import useResizeObserver from '@react-hook/resize-observer';

// Never more than the height of the window, like the table itself.
const applyMinHeight = (element: HTMLElement | null, height: number) => {
  if (height) {
    element?.style.setProperty('min-height', `min(${height}px, 100vh)`);
  } else {
    element?.style.removeProperty('min-height');
  }
};

/**
 * Keeps the table from getting shorter when its rows change, e.g. when users go to the last page, which has fewer rows.
 * The table keeps the tallest height it had, up to the height of the window, as its minimum height. Changing the page
 * size or resizing the window starts over, so the table can get shorter again.
 *
 * A table that fills the height of its parent doesn't change its height anyway, so this only affects tables whose
 * parent has no height.
 */
const useStableTableHeight = (frameRef: React.RefObject<HTMLElement>, rows: unknown, pageSize: number | undefined) => {
  // The height before the rows changed. The resize observer reports a new height only after the new rows rendered.
  const lastHeight = useRef(0);
  const minHeight = useRef(0);
  const previousPageSize = useRef(pageSize);
  const isFirstRender = useRef(true);

  useResizeObserver(frameRef, (entry) => {
    lastHeight.current = entry.borderBoxSize?.[0]?.blockSize ?? entry.contentRect.height;
  });

  // Runs before the new rows are painted, so the table doesn't shrink for a frame.
  useLayoutEffect(() => {
    if (isFirstRender.current) {
      isFirstRender.current = false;

      return;
    }

    if (previousPageSize.current !== pageSize) {
      previousPageSize.current = pageSize;
      minHeight.current = 0;
      applyMinHeight(frameRef.current, 0);

      return;
    }

    minHeight.current = Math.max(minHeight.current, lastHeight.current);
    applyMinHeight(frameRef.current, minHeight.current);
  }, [frameRef, rows, pageSize]);

  useEffect(() => {
    const reset = () => {
      minHeight.current = 0;
      applyMinHeight(frameRef.current, 0);
    };

    window.addEventListener('resize', reset);

    return () => window.removeEventListener('resize', reset);
  }, [frameRef]);
};

export default useStableTableHeight;
