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

const largestFittingFontSize = (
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

  let low = 1;
  let high = Math.floor(height);
  const start = Math.min(Math.max(currentFontSize, low), high);

  if (fits(start)) {
    low = start;

    if (low < high) {
      if (fits(low + 1)) {
        low += 1;
      } else {
        high = low;
      }
    }
  } else {
    high = start - 1;
  }

  while (low < high) {
    const mid = Math.ceil((low + high) / 2);

    if (fits(mid)) {
      low = mid;
    } else {
      high = mid - 1;
    }
  }

  style.fontSize = '';

  return low;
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

    lastFontSize.current = largestFittingFontSize(container, content, width, height, lastFontSize.current);
    setFontSize(lastFontSize.current);
  }, [target, _container, height, width, children]);

  return fontSize;
};

const AutoFontSizer = ({ children, target = null, height, width, alignment = undefined }: Props) => {
  const _container = useRef<HTMLElement | undefined>();
  const fontSize = useAutoFontSize(target, _container, height, width, children);
  const _mixedContainer: { current } = _container;

  return (
    <FontSize $alignment={alignment} fontSize={fontSize} ref={_mixedContainer}>
      {children}
    </FontSize>
  );
};

export default AutoFontSizer;
