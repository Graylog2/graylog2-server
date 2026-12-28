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
const NEAR = 1.6;
const FAR = 38;
const CAMERA_HEIGHT = 2.6;
const FOCAL_LENGTH = 0.9;
const HORIZON = 0.6;
const SPEED = 0.8;
const MAX_HEIGHT = 5;
const VALLEY_START = 2;
const VALLEY_END = 11;

const STAR_COUNT = 350;
const STAR_NEAR = 0.08;
const STAR_SPEED = 0.06;
const STAR_TRAIL = 0.012;
const STAR_SIZE = 2.2;
const STAR_COLOR = '#cdf3ff';

const LOW_COLOR = '#3a3fb0';
const HIGH_COLOR = '#03c3ff';

// Resolution of the glow relative to the frame. The smaller, the wider the glow.
const GLOW_SCALES = [1 / 4, 1 / 10];
const GLOW_OPACITY = 0.9;

const smoothstep = (value: number) => {
  const clamped = Math.min(1, Math.max(0, value));

  return clamped * clamped * (3 - 2 * clamped);
};

const lerp = (from: number, to: number, fraction: number) => from + (to - from) * fraction;

const random = (x: number, z: number) => {
  let hash = Math.imul(x, 374761393) ^ Math.imul(z, 668265263);
  hash = Math.imul(hash ^ (hash >>> 13), 1274126177);

  return ((hash ^ (hash >>> 16)) >>> 0) / 4294967296;
};

const smoothNoise = (x: number, z: number) => {
  const column = Math.floor(x);
  const row = Math.floor(z);
  const fractionX = smoothstep(x - column);
  const fractionZ = smoothstep(z - row);

  return lerp(
    lerp(random(column, row), random(column + 1, row), fractionX),
    lerp(random(column, row + 1), random(column + 1, row + 1), fractionX),
    fractionZ,
  );
};

// Smooth hills with a random value per grid point, resembling the jagged bars of a message histogram.
// The center stays flat to keep the logo readable.
const terrainHeight = (x: number, z: number) => {
  const valley = smoothstep((Math.abs(x) - VALLEY_START) / (VALLEY_END - VALLEY_START));
  const volume = smoothNoise(x / 5, z / 5) ** 1.5;

  return MAX_HEIGHT * valley * volume * (0.55 + 0.45 * random(x, z));
};

type Point = { x: number; y: number };

const tracePolyline = (context: CanvasRenderingContext2D, points: Array<Point>) => {
  context.beginPath();
  points.forEach(({ x, y }) => context.lineTo(x, y));
};

/* eslint-disable no-param-reassign */
// Stars start spread across the sky at depth 1 and fly past the camera, away from the terrain's vanishing point.
const renderStars = (
  context: CanvasRenderingContext2D,
  width: number,
  height: number,
  pixelRatio: number,
  t: number,
) => {
  const horizon = height * HORIZON;

  context.strokeStyle = STAR_COLOR;
  context.lineCap = 'round';

  for (let star = 0; star < STAR_COUNT; star += 1) {
    const progress = t * STAR_SPEED + star / STAR_COUNT;
    const cycle = Math.floor(progress);
    const depth = lerp(1, STAR_NEAR, progress - cycle);
    const x = (random(star, 2 * cycle) - 0.5) * width;
    const y = -random(star, 2 * cycle + 1) * horizon;
    const tailDepth = depth + STAR_TRAIL;
    const closeness = 1 - depth;

    context.globalAlpha = smoothstep(closeness / 0.6);
    context.lineWidth = pixelRatio * lerp(0.6, STAR_SIZE, closeness);
    context.beginPath();
    context.moveTo(width / 2 + x / tailDepth, horizon + y / tailDepth);
    context.lineTo(width / 2 + x / depth, horizon + y / depth);
    context.stroke();
  }

  context.globalAlpha = 1;
};

// Expects to be blended with `screen`, where the black that hides covered lines is invisible.
export const renderTerrainFrame = (
  context: CanvasRenderingContext2D,
  width: number,
  height: number,
  pixelRatio: number,
  t: number,
) => {
  const focalLength = height * FOCAL_LENGTH;
  const horizon = height * HORIZON;
  const halfColumns = Math.ceil((width / 2 / focalLength) * FAR) + 1;
  const position = t * SPEED;
  const firstRow = Math.ceil(position + NEAR);
  const lastRow = Math.floor(position + FAR);

  context.clearRect(0, 0, width, height);
  // Drawn first, so the hills cover them.
  renderStars(context, width, height, pixelRatio, t);

  context.lineWidth = pixelRatio;
  context.lineJoin = 'round';
  context.fillStyle = '#000';

  let previous: Array<Point> | undefined;

  // Back to front, so closer hills cover the ones behind them.
  for (let row = lastRow; row >= firstRow; row -= 1) {
    const depth = row - position;
    const scale = focalLength / depth;
    const ground = horizon + CAMERA_HEIGHT * scale;
    const visibleColumns = Math.min(halfColumns, Math.ceil(width / 2 / scale) + 2);
    const points: Array<Point> = [];

    // Off-screen columns are kept at the edge, so all rows have the same number of points.
    for (let column = -halfColumns; column <= halfColumns; column += 1) {
      const x = Math.min(visibleColumns, Math.max(-visibleColumns, column));
      points.push({ x: width / 2 + x * scale, y: ground - terrainHeight(x, row) * scale });
    }

    const gradient = context.createLinearGradient(0, ground, 0, ground - MAX_HEIGHT * 0.6 * scale);
    gradient.addColorStop(0, LOW_COLOR);
    gradient.addColorStop(1, HIGH_COLOR);
    context.strokeStyle = gradient;

    const alpha = smoothstep((FAR - depth) / (FAR * 0.6));
    context.globalAlpha = alpha;

    if (previous) {
      context.beginPath();

      for (let i = halfColumns - visibleColumns; i <= halfColumns + visibleColumns; i += 1) {
        context.moveTo(previous[i].x, previous[i].y);
        context.lineTo(points[i].x, points[i].y);
      }

      context.stroke();
    }

    context.globalAlpha = 1;
    tracePolyline(context, points);
    context.lineTo(points[points.length - 1].x, ground + pixelRatio);
    context.lineTo(points[0].x, ground + pixelRatio);
    context.fill();

    context.globalAlpha = alpha;
    tracePolyline(context, points);
    context.stroke();

    previous = points;
  }

  context.globalAlpha = 1;
};

// Adds scaled-down copies of the frame on top of it. Scaling them back up blurs them, which is cheaper than a filter.
export const renderGlow = (context: CanvasRenderingContext2D, buffer: CanvasRenderingContext2D, pixelRatio: number) => {
  const { width, height } = context.canvas;
  const sizes = GLOW_SCALES.map((scale) => ({
    width: Math.ceil((width * scale) / pixelRatio),
    height: Math.ceil((height * scale) / pixelRatio),
  }));

  buffer.canvas.width = sizes[0].width;
  buffer.canvas.height = sizes.reduce((sum, size) => sum + size.height + 1, 0);
  buffer.imageSmoothingQuality = 'high';

  let y = 0;

  sizes.forEach((size) => {
    buffer.drawImage(context.canvas, 0, y, size.width, size.height);
    y += size.height + 1;
  });

  context.globalCompositeOperation = 'lighter';
  context.globalAlpha = GLOW_OPACITY;
  y = 0;

  sizes.forEach((size) => {
    context.drawImage(buffer.canvas, 0, y, size.width, size.height, 0, 0, width, height);
    y += size.height + 1;
  });

  context.globalCompositeOperation = 'source-over';
  context.globalAlpha = 1;
};
