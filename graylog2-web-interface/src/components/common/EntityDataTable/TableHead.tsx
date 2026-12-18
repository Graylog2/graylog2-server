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
import { useCallback, useState } from 'react';
import styled, { css, createGlobalStyle } from 'styled-components';
import type { Header, HeaderGroup, ColumnPinningPosition } from '@tanstack/react-table';
import { flexRender } from '@tanstack/react-table';

import {
  columnTransformVar,
  columnOpacityVar,
  columnWidthVar,
  columnTransition,
  displayScrollRightIndicatorVar,
} from 'components/common/EntityDataTable/CSSVariables';
import { ACTIONS_COL_ID, RESIZE_HIT_AREA_OVERHANG } from 'components/common/EntityDataTable/Constants';
import ScrollShadow from 'theme/box-shadows/ScrollShadow';
import useForceUpdate from 'util/hooks/useForceUpdate';
import zIndices from 'theme/z-indices';
import { HOVER_TRANSITION } from 'theme/constants';

import type { EntityBase, ColumnMetaContext } from './types';

// Space between the column dividers of the header and the top and bottom edge of the header.
const HEADER_DIVIDER_INSET = 8;

const Thead = styled.thead(
  ({ theme }) => css`
    background-color: ${theme.colors.global.contentBackground};

    tr {
      background-color: ${theme.colors.table.head.background};
    }
  `,
);

export const Th = styled.th<{
  $colId: string;
  $hideEmptyTailBorder: boolean;
  $hideEmptyTailPinShadow: boolean;
  $hidePadding: boolean;
  $isOuterEdge: boolean;
  $pinningPosition: ColumnPinningPosition;
  $revealHeaderActions: boolean;
  $zIndex: number;
}>(
  ({
    $colId,
    $hideEmptyTailBorder,
    $hideEmptyTailPinShadow,
    $hidePadding,
    $isOuterEdge,
    $pinningPosition,
    $revealHeaderActions,
    $zIndex,
    theme,
  }) => css`
    position: relative;
    padding: 0 !important;
    z-index: ${$pinningPosition ? zIndices.tableHeaderCellPinned : $zIndex};
    font-weight: normal; // override the browser default bold th styling
    /* The column divider is drawn as a background, so it stops ${HEADER_DIVIDER_INSET}px before the top and bottom edge.
       The transparent border keeps the columns aligned with the body cells. */
    border-right-color: transparent !important;
    background-image: linear-gradient(${theme.colors.table.row.divider}, ${theme.colors.table.row.divider});
    background-size: 1px calc(100% - ${HEADER_DIVIDER_INSET * 2}px);
    background-position: right center;
    background-repeat: no-repeat;
    background-origin: border-box;
    width: var(${columnWidthVar($colId)});
    opacity: var(${columnOpacityVar($colId)}, 1);
    transform: var(${columnTransformVar($colId)}, translate3d(0, 0, 0));
    transition: var(${columnTransition()}, none);
    height: 100%; // required to be able to use height: 100% in child elements
    && {
      background-color: transparent;
    }

    ${
      $revealHeaderActions &&
      css`
        .header-action {
          opacity: 1;
        }
      `
    }

    ${
      $pinningPosition
        ? css`
            position: sticky;
            ${$pinningPosition === 'left' ? 'left' : 'right'}: 0;
            ${
              $pinningPosition === 'right' &&
              !$hideEmptyTailPinShadow &&
              css`
                box-shadow: inset -1px 0 0 ${theme.colors.table.row.divider};
              `
            }
          `
        : ''
    }

    ${
      $hidePadding &&
      css`
        && {
          padding: 0;
        }
      `
    }

    ${
      $colId === ACTIONS_COL_ID &&
      css`
        position: sticky;
        ${ScrollShadow('left')}
        &::before {
          display: var(${displayScrollRightIndicatorVar}, none);
        }
      `
    }

    ${
      $isOuterEdge &&
      css`
        /* The scroll container draws the right edge of the table, see EntityDataTable. */
        &&& {
          border-right-color: transparent !important;
          background-image: none;
        }
      `
    }

    ${
      $hideEmptyTailBorder &&
      css`
        && {
          border-right: none;
        }
      `
    }
  `,
);

const ResizeHitArea = styled.div<{ $isResizing: boolean; $constrainOverhang: boolean }>(
  ({ theme, $isResizing, $constrainOverhang }) => css`
    position: absolute;
    top: 0;
    bottom: 0;
    right: ${$constrainOverhang ? 0 : -RESIZE_HIT_AREA_OVERHANG}px;
    width: ${RESIZE_HIT_AREA_OVERHANG * ($constrainOverhang ? 1 : 2)}px;
    cursor: col-resize;
    touch-action: none;
    user-select: none;
    z-index: 1;

    &::after {
      content: '';
      position: absolute;
      top: 0;
      bottom: 0;
      width: 3px;
      transform: translateX(-50%);
      background-color: ${theme.colors.variant.info};
      opacity: ${$isResizing ? 1 : 0};
      transition: opacity ${HOVER_TRANSITION};
      ${
        $constrainOverhang
          ? css`
              right: -2px;
            `
          : css`
              left: 50%;
            `
      };
    }

    &:hover::after {
      opacity: 1;
    }
  `,
);

const RESIZING_BODY_CLASS = 'entity-data-table-resizing-column';

const ResizeCursorGlobalStyle = createGlobalStyle`
  body.${RESIZING_BODY_CLASS}, body.${RESIZING_BODY_CLASS} * {
    cursor: col-resize !important;
  }
`;

const TableHeaderCell = <Entity extends EntityBase>({
  header,
  isTailColumnEmpty,
  isOuterEdge,
  constrainResizeOverhang,
}: {
  header: Header<Entity, unknown>;
  isTailColumnEmpty: boolean;
  isOuterEdge: boolean;
  constrainResizeOverhang: boolean;
}) => {
  const columnMeta = header.column.columnDef.meta as ColumnMetaContext<Entity>;
  const isActionsColumn = header.column.id === ACTIONS_COL_ID;
  const forceUpdate = useForceUpdate();
  const [isHoveringResizeHandle, setIsHoveringResizeHandle] = useState(false);

  const bindResizeHandler = useCallback(
    (handler: (event: unknown) => void) => (event: unknown) => {
      handler(event);
      forceUpdate();
      document.body.classList.add(RESIZING_BODY_CLASS);

      const stopResizing = () => {
        forceUpdate();
        document.body.classList.remove(RESIZING_BODY_CLASS);
        window.removeEventListener('mouseup', stopResizing);
        window.removeEventListener('touchend', stopResizing);
      };

      window.addEventListener('mouseup', stopResizing);
      window.addEventListener('touchend', stopResizing);
    },
    [forceUpdate],
  );

  return (
    <Th
      key={header.id}
      colSpan={header.colSpan}
      $colId={header.column.id}
      $hideEmptyTailBorder={isActionsColumn && isTailColumnEmpty}
      $hideEmptyTailPinShadow={isActionsColumn && !header.column.columnDef.header}
      $hidePadding={columnMeta?.hideCellPadding}
      $isOuterEdge={isOuterEdge}
      $pinningPosition={header.column.getIsPinned()}
      $zIndex={zIndices.tableHeaderCell - header.index}
      $revealHeaderActions={isHoveringResizeHandle || header.column.getIsResizing()}>
      {header.isPlaceholder ? null : flexRender(header.column.columnDef.header, header.getContext())}
      {header.column.getCanResize() && (
        <ResizeHitArea
          onMouseDown={bindResizeHandler(header.getResizeHandler())}
          onTouchStart={bindResizeHandler(header.getResizeHandler())}
          onMouseEnter={() => setIsHoveringResizeHandle(true)}
          onMouseLeave={() => setIsHoveringResizeHandle(false)}
          $isResizing={header.column.getIsResizing()}
          $constrainOverhang={constrainResizeOverhang}
          role="separator"
          aria-label={`Resize ${columnMeta?.label ?? header.column.id} column`}
          title={`Resize ${columnMeta?.label ?? header.column.id} column`}
        />
      )}
    </Th>
  );
};

type Props<Entity extends EntityBase> = {
  columnWidths: { [colId: string]: number };
  headerGroups: Array<HeaderGroup<Entity>>;
};

const TableHead = <Entity extends EntityBase>({ columnWidths, headerGroups }: Props<Entity>) => {
  const isTailColumnEmpty = !columnWidths[ACTIONS_COL_ID];

  return (
    <Thead>
      <ResizeCursorGlobalStyle />
      {headerGroups.map((headerGroup) => (
        <tr key={headerGroup.id}>
          {headerGroup.headers.map((header, index) => {
            const isLastVisibleColumn = isTailColumnEmpty && index === headerGroup.headers.length - 2;

            return (
              <TableHeaderCell
                key={header.id}
                header={header}
                isTailColumnEmpty={isTailColumnEmpty}
                isOuterEdge={isLastVisibleColumn || (!isTailColumnEmpty && index === headerGroup.headers.length - 1)}
                constrainResizeOverhang={isLastVisibleColumn}
              />
            );
          })}
        </tr>
      ))}
    </Thead>
  );
};

export default TableHead;
