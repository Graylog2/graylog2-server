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
import useResizeObserver from '@react-hook/resize-observer';

import { ButtonToolbar, Button } from 'components/bootstrap';
import { HOVER_TRANSITION } from 'theme/constants';

// Height of the hover and active indicator lines. Both span the whole tab and sit on its bottom edge.
const INDICATOR_HEIGHT = 2;

// Tabs sit next to each other without a gap. Their padding spaces the labels.
const Container = styled(ButtonToolbar)`
  position: relative;
  gap: 0;
  margin-bottom: 10px;
`;

// The active indicator is a single line below the active tab. It slides to the new tab when the active tab changes.
// It only mounts once it has a position, so it doesn't slide in on page load.
const ActiveIndicator = styled.span(
  ({ theme }) => css`
    position: absolute;
    height: ${INDICATOR_HEIGHT}px;
    background-color: ${theme.colors.gray[50]};
    pointer-events: none;
    transition:
      left ${HOVER_TRANSITION},
      bottom ${HOVER_TRANSITION},
      width ${HOVER_TRANSITION};
  `,
);

export const TabButton = styled(Button)(
  ({ theme }) => css`
    font-family: ${theme.fonts.family.navigation};
    font-size: ${theme.fonts.size.navigation};
    color: ${theme.colors.text.primary};

    /* No border, so the hover line and the sliding active line both sit on the tab's outer edge. */
    && {
      position: relative;
      border: 0;
      font-weight: normal; /* Tab labels don't use the semibold weight of buttons. */
      padding-left: 1rem;
      padding-right: 1rem;
    }

    /* Hover line */
    &::after {
      content: '';
      position: absolute;
      right: 0;
      bottom: 0;
      left: 0;
      height: ${INDICATOR_HEIGHT}px;
      background-color: transparent;
      transition: background-color ${HOVER_TRANSITION};
    }

    &:hover,
    &:focus {
      background: inherit;
      text-decoration: none;
    }

    &:hover {
      color: inherit;

      &::after {
        background-color: ${theme.colors.gray[70]};
      }
    }

    /* The active tab shows the sliding ActiveIndicator instead of its own line. */
    &.active {
      color: ${theme.colors.text.primary};

      &::after {
        background-color: transparent;
      }
    }
  `,
);

TabButton.displayName = 'Button';

type IndicatorPosition = { left: number; bottom: number; width: number };

// Measures the active tab relative to the container, which is its offset parent. Uses the layout position, not
// getBoundingClientRect, so a transform on an ancestor doesn't move the indicator, e.g. while an expanded table row
// scales in. The layout position is rounded to whole pixels, so the indicator of a tab in the last row is aligned to
// the bottom of the container instead. Otherwise it would sit up to a pixel above the hover line of tabs with a
// fractional height.
const activeIndicatorPosition = (container: HTMLElement): IndicatorPosition | undefined => {
  const tab = container.querySelector<HTMLElement>('.active');

  if (!tab) {
    return undefined;
  }

  const tabs = Array.from(container.children).filter(
    (child): child is HTMLElement => child instanceof HTMLElement && child.getAttribute('aria-hidden') !== 'true',
  );
  const lastRowTop = Math.max(...tabs.map((child) => child.offsetTop));
  const isInLastRow = tab.offsetTop >= lastRowTop;

  return {
    left: tab.offsetLeft,
    bottom: isInLastRow ? 0 : container.clientHeight - tab.offsetTop - tab.offsetHeight,
    width: tab.offsetWidth,
  };
};

const useActiveIndicator = (containerRef: React.RefObject<HTMLDivElement>, activeKey: unknown) => {
  const [position, setPosition] = useState<IndicatorPosition | undefined>(undefined);

  const [activeTab, setActiveTab] = useState<HTMLElement | null>(null);

  const update = () => {
    if (containerRef.current) {
      setActiveTab(containerRef.current.querySelector<HTMLElement>('.active'));
      setPosition(activeIndicatorPosition(containerRef.current));
    }
  };

  useLayoutEffect(update, [containerRef, activeKey]);
  // Tabs change size when fonts load or the layout changes.
  useResizeObserver(containerRef, update);
  useResizeObserver(activeTab, update);

  return position;
};

type Props = React.PropsWithChildren<{
  /** Changes whenever another tab becomes active, so the indicator moves to it. */
  activeKey: unknown;
  role?: 'tablist';
  'aria-label'?: string;
}>;

/**
 * The look of our tabs: `TabButton`s next to each other, and a line below the active one (the button with the
 * `active` class), which slides to the next active tab. Used by `NavTabs` and `SectionTabs`.
 */
const TabBar = ({ activeKey, children = undefined, role = undefined, 'aria-label': ariaLabel = undefined }: Props) => {
  const containerRef = useRef<HTMLDivElement>(null);
  const position = useActiveIndicator(containerRef, activeKey);

  return (
    <Container ref={containerRef} role={role} aria-label={ariaLabel}>
      {children}
      {position && <ActiveIndicator style={position} aria-hidden />}
    </Container>
  );
};

export default TabBar;
