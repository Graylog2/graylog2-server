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
import { canZoomIn, getGraphHeight, getTrafficLimitLabel, getYAxis, getZoomedYAxis } from './trafficGraphLayout';

const GiB = 1024 ** 3;

describe('trafficGraphLayout', () => {
  describe('getYAxis', () => {
    it('ends at the highest tick without a traffic limit', () => {
      expect(getYAxis([1024, 2048, 4096]).range).toEqual([0, 4096]);
    });

    it('leaves room above the traffic limit, so its line is not cut off at the top of the graph', () => {
      const { range, tickvals } = getYAxis([19 * GiB], 100 * GiB);

      expect(tickvals[tickvals.length - 1]).toBe(100 * GiB);
      expect(range[0]).toBe(0);
      expect(range[1]).toBeCloseTo(105 * GiB);
    });
  });

  describe('getZoomedYAxis', () => {
    it('only covers the traffic', () => {
      expect(getZoomedYAxis([19 * GiB]).range).toEqual([0, 20 * GiB]);
    });
  });

  describe('canZoomIn', () => {
    it('is possible when the zoomed y-axis ends below the traffic limit', () => {
      expect(canZoomIn([19 * GiB], 100 * GiB)).toBe(true);
      expect(canZoomIn([95 * GiB], 100 * GiB)).toBe(true);
    });

    it('is not possible when the zoomed y-axis reaches the traffic limit, although the traffic stays below it', () => {
      // 98 GiB rounds up to a zoomed y-axis ending at 100 GiB
      expect(canZoomIn([98 * GiB], 100 * GiB)).toBe(false);
      // 4.2 GiB rounds up to 5 GiB, above the limit of about 4.66 GiB
      expect(canZoomIn([4.2 * GiB], 5_000_000_000)).toBe(false);
      // 11 GiB rounds up to 15 GiB
      expect(canZoomIn([11 * GiB], 14 * GiB)).toBe(false);
    });

    it('is not possible without a traffic limit', () => {
      expect(canZoomIn([19 * GiB], undefined)).toBe(false);
    });

    it('is not possible without traffic', () => {
      expect(canZoomIn([0, 0], 100 * GiB)).toBe(false);
      expect(canZoomIn([], 100 * GiB)).toBe(false);
    });

    it('is not possible when the traffic exceeds the traffic limit', () => {
      expect(canZoomIn([130 * GiB], 100 * GiB)).toBe(false);
    });
  });

  describe('getTrafficLimitLabel', () => {
    it('includes the traffic limit in a readable unit', () => {
      expect(getTrafficLimitLabel(100 * GiB)).toBe('Licensed traffic limit: 100.0 GiB');
      expect(getTrafficLimitLabel(5_000_000_000)).toBe('Licensed traffic limit: 4.7 GiB');
    });
  });

  describe('getGraphHeight', () => {
    it('adds room for the traffic limit legend', () => {
      expect(getGraphHeight(undefined)).toBe(200);
      expect(getGraphHeight(100 * GiB)).toBe(230);
    });
  });
});
