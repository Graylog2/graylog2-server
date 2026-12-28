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
import { render, screen } from 'wrappedTestingLibrary';

import AutoFontSizer from './AutoFontSizer';

/* eslint-disable testing-library/no-node-access -- font size is applied to the sizer container, which has no role or text */

type Metrics = (fontSize: number) => { width: number; height: number };

const fontSizeOf = (element: HTMLElement) =>
  parseFloat(element.style.fontSize || window.getComputedStyle(element).fontSize);

const mockContentMetrics = (metrics: Metrics) => {
  const measuredFontSizes = new Set<number>();
  const measure = (element: HTMLElement) => {
    if (element.dataset.testid !== 'content') {
      return { width: 0, height: 0 };
    }

    if (element.parentElement.style.fontSize) {
      measuredFontSizes.add(fontSizeOf(element.parentElement));
    }

    return metrics(fontSizeOf(element.parentElement));
  };

  jest.spyOn(HTMLElement.prototype, 'offsetWidth', 'get').mockImplementation(function offsetWidth(this: HTMLElement) {
    return measure(this).width;
  });
  jest.spyOn(HTMLElement.prototype, 'offsetHeight', 'get').mockImplementation(function offsetHeight(this: HTMLElement) {
    return measure(this).height;
  });

  return measuredFontSizes;
};

const renderedFontSize = async () => fontSizeOf((await screen.findByText('Foo')).parentElement);

const renderSizer = (width: number, height: number) =>
  render(
    <AutoFontSizer width={width} height={height}>
      <span data-testid="content">Foo</span>
    </AutoFontSizer>,
  );

describe('AutoFontSizer', () => {
  afterEach(() => {
    jest.restoreAllMocks();
  });

  it('uses default size if element does not provide dimensions', async () => {
    const target = { current: undefined };
    render(
      <AutoFontSizer width={300} height={300} target={target}>
        <span>Foo</span>
      </AutoFontSizer>,
    );

    expect(await renderedFontSize()).toBe(20);
  });

  it('keeps default size if content has no dimensions', async () => {
    mockContentMetrics(() => ({ width: 0, height: 0 }));

    renderSizer(300, 300);

    expect(await renderedFontSize()).toBe(20);
  });

  it('uses the largest font size for which the content fits', async () => {
    mockContentMetrics((fontSize) => ({ width: Math.ceil(fontSize * 3.3), height: fontSize }));

    renderSizer(300, 300);

    expect(await renderedFontSize()).toBe(90);
  });

  it('is limited by the container height', async () => {
    mockContentMetrics((fontSize) => ({ width: fontSize, height: fontSize }));

    renderSizer(300, 50);

    expect(await renderedFontSize()).toBe(50);
  });

  it('does not shrink very long content below a readable size', async () => {
    mockContentMetrics((fontSize) => ({ width: fontSize * 500, height: fontSize }));

    renderSizer(300, 200);

    expect(await renderedFontSize()).toBe(8);
  });

  it('settles when content size does not scale linearly with the font size', async () => {
    mockContentMetrics((fontSize) => ({
      width: Math.round(fontSize * (fontSize <= 20 ? 14.1 : 14.4)),
      height: fontSize,
    }));

    renderSizer(300, 300);

    expect(await renderedFontSize()).toBe(20);
  });

  it('only checks the current and next font size if the dimensions did not change', async () => {
    const measuredFontSizes = mockContentMetrics((fontSize) => ({ width: fontSize * 2, height: fontSize }));

    const { rerender } = renderSizer(300, 300);

    expect(await renderedFontSize()).toBe(150);

    measuredFontSizes.clear();

    rerender(
      <AutoFontSizer width={300} height={300}>
        <span data-testid="content">Foo</span>
      </AutoFontSizer>,
    );

    expect(await renderedFontSize()).toBe(150);
    expect([...measuredFontSizes]).toEqual([150, 151]);
  });

  it('changes font size upon resize', async () => {
    mockContentMetrics((fontSize) => ({ width: fontSize * 2, height: fontSize }));

    const { rerender } = renderSizer(300, 300);

    expect(await renderedFontSize()).toBe(150);

    rerender(
      <AutoFontSizer width={125} height={125}>
        <span data-testid="content">Foo</span>
      </AutoFontSizer>,
    );

    expect(await renderedFontSize()).toBe(62);
  });
});
