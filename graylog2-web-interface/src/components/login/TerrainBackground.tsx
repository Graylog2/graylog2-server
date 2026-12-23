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
import { useEffect, useRef } from 'react';
import styled from 'styled-components';

import { renderGlow, renderTerrainFrame } from './terrain';

const FRAME_INTERVAL = 1000 / 30;
const MAX_PIXEL_RATIO = 2;

const Canvas = styled.canvas`
  z-index: -1;
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  display: block;
  mix-blend-mode: screen;
  opacity: 0.8;
`;

const prefersReducedMotion = () => window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false;

const TerrainBackground = () => {
  const canvasRef = useRef<HTMLCanvasElement>(null);

  useEffect(() => {
    const canvas = canvasRef.current;
    const context = canvas?.getContext('2d');

    const glowBuffer = document.createElement('canvas').getContext('2d');

    if (!canvas || !context || !glowBuffer) {
      return undefined;
    }

    const animate = !prefersReducedMotion();
    let frameId: number | undefined;
    let lastDrawTime: number | undefined;

    const draw = (time: number) => {
      // Small tolerance, so frames at the display's refresh rate don't miss the interval by a fraction.
      if (lastDrawTime === undefined || time - lastDrawTime >= FRAME_INTERVAL - 2) {
        lastDrawTime = time;
        const pixelRatio = Math.min(window.devicePixelRatio || 1, MAX_PIXEL_RATIO);
        const width = Math.max(1, Math.round(canvas.clientWidth * pixelRatio));
        const height = Math.max(1, Math.round(canvas.clientHeight * pixelRatio));

        if (canvas.width !== width || canvas.height !== height) {
          canvas.width = width;
          canvas.height = height;
        }

        renderTerrainFrame(context, width, height, pixelRatio, time / 1000);
        renderGlow(context, glowBuffer, pixelRatio);
      }

      if (animate) {
        frameId = window.requestAnimationFrame(draw);
      }
    };

    const scheduleDraw = () => {
      // eslint-disable-next-line compat/compat
      frameId = window.requestAnimationFrame(draw);
    };

    scheduleDraw();

    if (!animate) {
      window.addEventListener('resize', scheduleDraw);
    }

    return () => {
      window.removeEventListener('resize', scheduleDraw);

      if (frameId !== undefined) {
        window.cancelAnimationFrame(frameId);
      }
    };
  }, []);

  return <Canvas ref={canvasRef} aria-hidden="true" />;
};

export default TerrainBackground;
