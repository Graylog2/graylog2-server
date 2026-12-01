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
export const ZOOM_LEVELS = [1, 1.5, 2, 3, 4];
const MIN_ZOOM = ZOOM_LEVELS[0];
const MAX_ZOOM = ZOOM_LEVELS[ZOOM_LEVELS.length - 1];

// Wheel zoom is continuous, so buttons and keys move on to the next level from wherever it stopped.
export const zoomIn = (zoom: number) => ZOOM_LEVELS.find((level) => level > zoom + 0.01) ?? MAX_ZOOM;
export const zoomOut = (zoom: number) => ZOOM_LEVELS.findLast((level) => level < zoom - 0.01) ?? MIN_ZOOM;

const LINE_HEIGHT_PX = 16;
// Mouse wheels scroll ~100px per notch, trackpad pinches a few px per event; capping keeps a notch to one step.
const MAX_WHEEL_DELTA_PX = 50;
const WHEEL_SENSITIVITY = 0.01;

export const zoomByWheel = (zoom: number, { deltaY, deltaMode }: Pick<WheelEvent, 'deltaY' | 'deltaMode'>) => {
  const delta = deltaMode === WheelEvent.DOM_DELTA_LINE ? deltaY * LINE_HEIGHT_PX : deltaY;
  const capped = Math.max(-MAX_WHEEL_DELTA_PX, Math.min(MAX_WHEEL_DELTA_PX, delta));

  return Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom * Math.exp(-capped * WHEEL_SENSITIVITY)));
};

// A point of the viewport, and where it is on the content as a fraction of its size.
export type Anchor = { left: number; top: number; x: number; y: number };

export const anchorAt = (viewport: HTMLElement, point?: { clientX: number; clientY: number }): Anchor => {
  const rect = viewport.getBoundingClientRect();
  const left = point ? point.clientX - rect.left : viewport.clientWidth / 2;
  const top = point ? point.clientY - rect.top : viewport.clientHeight / 2;

  return {
    left,
    top,
    x: (viewport.scrollLeft + left) / viewport.scrollWidth,
    y: (viewport.scrollTop + top) / viewport.scrollHeight,
  };
};

export const scrollPositionFor = (viewport: HTMLElement, { left, top, x, y }: Anchor) => ({
  scrollLeft: x * viewport.scrollWidth - left,
  scrollTop: y * viewport.scrollHeight - top,
});

// Mermaid's labels: dragging and double-clicking them keep selecting text.
export const TEXT_SELECTOR = 'text, foreignObject';

export const isOverText = (target: EventTarget | null) =>
  target instanceof Element && target.closest(TEXT_SELECTOR) !== null;

const DOUBLE_CLICK_ZOOM = 2;

export const zoomByDoubleClick = (zoom: number) => (zoom > MIN_ZOOM ? MIN_ZOOM : DOUBLE_CLICK_ZOOM);

const KEYBOARD_MOVE_PX = 50;

export const ARROW_KEY_MOVES: Record<string, { left: number; top: number }> = {
  ArrowLeft: { left: -KEYBOARD_MOVE_PX, top: 0 },
  ArrowRight: { left: KEYBOARD_MOVE_PX, top: 0 },
  ArrowUp: { left: 0, top: -KEYBOARD_MOVE_PX },
  ArrowDown: { left: 0, top: KEYBOARD_MOVE_PX },
};
