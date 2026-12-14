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
import React from 'react';
import { Pagination as MantinePagination } from '@mantine/core';
import styled, { css } from 'styled-components';

import buttonVariantColors from 'components/bootstrap/buttonVariantColors';
import { BUTTON_HEIGHTS, BUTTON_ICON_SIZES } from 'components/bootstrap/Button';
import { HOVER_TRANSITION } from 'theme/constants';

import Icon from './Icon';

type Props = {
  currentPage: number;
  totalPages: number;
  boundaryPagesRange?: number;
  siblingPagesRange?: number;
  hidePreviousAndNextPageLinks?: boolean;
  hideFirstAndLastPageLinks?: boolean;
  disabled?: boolean;
  onChange?: (nextPage: number) => void;
  warnIfPageOutOfBounds?: boolean;
};

const controlAriaLabels = {
  first: 'Open first page',
  previous: 'Open previous page',
  next: 'Open next page',
  last: 'Open last page',
};

export enum ICON_NAMES {
  FIRST = 'keyboard_double_arrow_left',
  PREVIOUS = 'chevron_left',
  NEXT = 'chevron_right',
  LAST = 'keyboard_double_arrow_right',
}

const PrevIcon = () => <Icon name={ICON_NAMES.PREVIOUS} />;
const NextIcon = () => <Icon name={ICON_NAMES.NEXT} />;
const FirstIcon = () => <Icon name={ICON_NAMES.FIRST} />;
const LastIcon = () => <Icon name={ICON_NAMES.LAST} />;

// The page buttons look like light gray icon buttons (IconButton with variant="light" and size="xs"), without borders.
// The active page uses the filled blue button colors.
const StyledPagination = styled(MantinePagination)(({ theme }) => {
  const gray = buttonVariantColors(theme.colors, 'default', 'light');
  const active = buttonVariantColors(theme.colors, 'primary', 'filled');

  return css`
    margin-top: 10px;
    overflow: hidden;
    padding-bottom: 2px;

    .mantine-Group-root {
      gap: ${theme.spacings.sm};
      justify-content: center;
    }

    .mantine-Pagination-control {
      height: ${BUTTON_HEIGHTS.xs};
      min-width: ${BUTTON_HEIGHTS.xs};
      padding: 0 ${theme.spacings.xs};
      border: none;
      border-radius: var(--mantine-radius-xxs);
      background-color: ${gray.background};
      color: ${gray.text};
      font-size: ${theme.fonts.size.small};
      transition: background-color ${HOVER_TRANSITION};

      .material-symbols-rounded {
        font-size: ${BUTTON_ICON_SIZES.xs}px;
      }

      &:hover:not([data-active], :disabled, [data-disabled]) {
        background-color: ${gray.hoverBackground};
      }

      &[data-active] {
        background-color: ${active.background};
        color: ${active.text};

        &:hover {
          background-color: ${active.hoverBackground};
        }
      }

      &:disabled,
      &[data-disabled] {
        background-color: ${gray.disabledBackground};
        color: ${theme.colors.text.disabled};
        opacity: 1;
      }
    }
  `;
});

const Pagination = ({
  currentPage,
  totalPages,
  boundaryPagesRange = 1,
  siblingPagesRange = 1,
  hidePreviousAndNextPageLinks = false,
  hideFirstAndLastPageLinks = false,
  disabled = false,
  onChange = () => {},
  warnIfPageOutOfBounds = true,
}: Props) => {
  if (totalPages <= 1) {
    return null;
  }

  if (currentPage > totalPages) {
    if (warnIfPageOutOfBounds) {
      // eslint-disable-next-line no-console
      console.warn('Pagination: `currentPage` prop should not be larger than `totalPages` prop.');
    }

    return null;
  }

  return (
    <StyledPagination
      value={currentPage}
      total={totalPages}
      boundaries={boundaryPagesRange}
      siblings={siblingPagesRange}
      withControls={!hidePreviousAndNextPageLinks}
      withEdges={!hideFirstAndLastPageLinks}
      disabled={disabled}
      onChange={onChange}
      previousIcon={PrevIcon}
      nextIcon={NextIcon}
      firstIcon={FirstIcon}
      lastIcon={LastIcon}
      getControlProps={(control) => ({ 'aria-label': controlAriaLabels[control] })}
      getItemProps={(page) => ({
        'aria-label': `Open page ${page}`,
        ...(page === currentPage ? { title: 'Active page' } : {}),
      })}
      data-testid="graylog-pagination"
    />
  );
};

export default Pagination;
