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
import React, { useLayoutEffect, useRef, useState } from 'react';
import styled, { css } from 'styled-components';

/**
 * This component will calculate the largest possible font size for which the provided child fits into the given dimensions.
 */

// Content that does not fit at this size is cut off instead of becoming unreadable.
const MIN_FONT_SIZE = 8;

type Alignment = 'center' | 'bottom-right' | 'bottom-left';

const FontSize = styled.div<{ fontSize: number; $alignment: Alignment | undefined }>`
  height: 100%;
  width: 100%;
  overflow: hidden;
  font-size: ${(props) => props.fontSize}px;
  line-height: 1;
  white-space: nowrap;
  ${(props) =>
    props.$alignment === 'center'
      ? css`
          display: flex;
          justify-content: center;
          align-items: center;
        `
      : ''}
  ${(props) =>
    props.$alignment === 'bottom-right'
      ? css`
          display: flex;
          justify-content: flex-end;
          align-items: flex-end;
        `
      : ''}

  ${(props) =>
    props.$alignment === 'bottom-left'
      ? css`
          display: flex;
          justify-content: flex-start;
          align-items: flex-end;
        `
      : ''}
`;

type ElementWithDimensions = {
  offsetHeight: number;
  offsetWidth: number;
};

type Props = {
  children: React.ReactElement;
  target?: React.Ref<any> | ElementWithDimensions;
  height: number;
  width: number;
  alignment?: Alignment;
};

const isMeasurable = (element): element is ElementWithDimensions =>
  Number.isFinite(element?.offsetWidth) &&
  Number.isFinite(element?.offsetHeight) &&
  (element.offsetWidth > 0 || element.offsetHeight > 0);

const searchLargest = (fits: (fontSize: number) => boolean, low: number, high: number): number => {
  if (low >= high) {
    return low;
  }

  const mid = Math.ceil((low + high) / 2);

  return fits(mid) ? searchLargest(fits, mid, high) : searchLargest(fits, low, mid - 1);
};

const largestFittingFontSize = (fits: (fontSize: number) => boolean, maxFontSize: number, currentFontSize: number) => {
  const start = Math.min(Math.max(currentFontSize, MIN_FONT_SIZE), maxFontSize);

  if (!fits(start)) {
    return searchLargest(fits, MIN_FONT_SIZE, start - 1);
  }

  // Usually nothing changed, so check the next size before searching all larger ones.
  return start < maxFontSize && fits(start + 1) ? searchLargest(fits, start + 1, maxFontSize) : start;
};

const measureFontSize = (
  container: HTMLElement,
  content: ElementWithDimensions,
  width: number,
  height: number,
  currentFontSize: number,
) => {
  const { style } = container;
  const fits = (fontSize: number) => {
    style.fontSize = `${fontSize}px`;

    return content.offsetWidth <= width && content.offsetHeight <= height;
  };

  const maxFontSize = Math.max(MIN_FONT_SIZE, Math.floor(height));
  const fontSize = largestFittingFontSize(fits, maxFontSize, currentFontSize);
  style.fontSize = '';

  return fontSize;
};

const useAutoFontSize = (target, _container, height, width, children) => {
  const [fontSize, setFontSize] = useState(20);
  const lastFontSize = useRef(fontSize);

  useLayoutEffect(() => {
    const container = _container.current;
    const content = target ?? container?.children?.[0];

    if (!container || !isMeasurable(content) || !(height >= 1) || !(width >= 1)) {
      return;
    }

    lastFontSize.current = measureFontSize(container, content, width, height, lastFontSize.current);
    setFontSize(lastFontSize.current);
  }, [target, _container, height, width, children]);

  return fontSize;
};

const AutoFontSizer = ({ children, target = null, height, width, alignment = undefined }: Props) => {
  const _container = useRef<HTMLElement | undefined>(undefined);
  const fontSize = useAutoFontSize(target, _container, height, width, children);
  const _mixedContainer: { current } = _container;

  return (
    <FontSize $alignment={alignment} fontSize={fontSize} ref={_mixedContainer}>
      {children}
    </FontSize>
  );
};

export default AutoFontSizer;
