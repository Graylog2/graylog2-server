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
import { useLayoutEffect, useRef, useState } from 'react';
import styled, { css } from 'styled-components';

import { Button } from 'components/bootstrap';
import IconButton from 'components/common/IconButton';
import useElementDimensions from 'hooks/useElementDimensions';

export const ZOOM_LEVELS = [1, 1.5, 2, 3, 4];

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

type Center = { x: number; y: number };

const centerOf = (element: HTMLElement): Center => ({
  x: (element.scrollLeft + element.clientWidth / 2) / element.scrollWidth,
  y: (element.scrollTop + element.clientHeight / 2) / element.scrollHeight,
});

type Props = React.PropsWithChildren<{
  onClose: () => void;
}>;

const ZoomableContent = ({ children = undefined, onClose }: Props) => {
  const [levelIndex, setLevelIndex] = useState(0);
  const viewportRef = useRef<HTMLDivElement>(null);
  const scaledRef = useRef<HTMLDivElement>(null);
  const center = useRef<Center>(undefined);
  const { width, height } = useElementDimensions(scaledRef, 0);
  const zoom = ZOOM_LEVELS[levelIndex];

  const changeLevel = (nextIndex: number) => {
    if (viewportRef.current) {
      center.current = centerOf(viewportRef.current);
    }

    setLevelIndex(nextIndex);
  };

  // Zooming keeps the part in the middle of the viewport in place.
  useLayoutEffect(() => {
    const viewport = viewportRef.current;

    if (viewport && center.current) {
      viewport.scrollLeft = center.current.x * viewport.scrollWidth - viewport.clientWidth / 2;
      viewport.scrollTop = center.current.y * viewport.scrollHeight - viewport.clientHeight / 2;
    }
  }, [zoom]);

  return (
    <>
      <Toolbar>
        <IconButton
          name="zoom_out"
          title="Zoom out"
          disabled={levelIndex === 0}
          onClick={() => changeLevel(levelIndex - 1)}
        />
        <Button bsStyle="transparent" bsSize="xs" title="Reset zoom" onClick={() => changeLevel(0)}>
          {`${Math.round(zoom * 100)}%`}
        </Button>
        <IconButton
          name="zoom_in"
          title="Zoom in"
          disabled={levelIndex === ZOOM_LEVELS.length - 1}
          onClick={() => changeLevel(levelIndex + 1)}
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
