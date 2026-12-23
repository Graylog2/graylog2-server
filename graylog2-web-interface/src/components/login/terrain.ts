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

const LOW_COLOR = '#3a3fb0';
const HIGH_COLOR = '#03c3ff';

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
