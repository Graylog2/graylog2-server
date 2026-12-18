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
import { useMemo, useState, useCallback, useRef } from 'react';
import styled, { css } from 'styled-components';

import { ButtonToolbar } from 'components/bootstrap';
import { TABLE_BORDER_WIDTH } from 'components/bootstrap/Table';
import ColumnsVisibilitySelect from 'components/common/EntityDataTable/ColumnsVisibilitySelect';
import type { Sort } from 'stores/PaginationTypes';
import { PageSizeSelect } from 'components/common';
import SelectedEntitiesProvider from 'components/common/EntityDataTable/contexts/SelectedEntitiesProvider';
import MetaDataProvider from 'components/common/EntityDataTable/contexts/MetaDataProvider';
import useTable from 'components/common/EntityDataTable/hooks/useTable';
import useElementWidths from 'components/common/EntityDataTable/hooks/useElementWidths';
import useVisibleColumnOrder from 'components/common/EntityDataTable/hooks/useVisibleColumnOrder';
import TableDndProvider from 'components/common/EntityDataTable/TableDndProvider';
import Table from 'components/common/EntityDataTable/Table';
import DndStylesContext from 'components/common/EntityDataTable/contexts/DndStylesContext';
import {
  actionsHeaderWidthVar,
  columnOpacityVar,
  columnTransition,
  columnTransformVar,
  columnWidthVar,
  displayScrollRightIndicatorVar,
  scrollContainerWidthVar,
  tableMinWidthVar,
} from 'components/common/EntityDataTable/CSSVariables';
import useHeaderMinWidths from 'components/common/EntityDataTable/hooks/useHeaderMinWidths';
import useColumnDefinitions from 'components/common/EntityDataTable/hooks/useColumnDefinitions';
import useColumnRenderers from 'components/common/EntityDataTable/hooks/useColumnRenderers';
import useAuthorizedColumnSchemas from 'components/common/EntityDataTable/hooks/useAuthorizedColumnSchemas';
import useIntersectionObserver from 'hooks/useIntersectionObserver';
import useStableTableHeight from 'components/common/EntityDataTable/hooks/useStableTableHeight';
import {
  ACTIONS_COL_ID,
  CELL_PADDING_HORIZONTAL,
  ENTITY_DATA_TABLE_CLASS,
} from 'components/common/EntityDataTable/Constants';
import ActiveSliceColContext from 'components/common/EntityDataTable/contexts/ActiveSliceColContext';
import useInternalLayoutPreferences from 'components/common/EntityDataTable/hooks/useInternalLayoutPreferences';

import type {
  ColumnRenderers,
  ColumnSchema,
  EntityBase,
  ColumnPreferences,
  ExpandedSectionRenderers,
  RowOverride,
} from './types';
import ExpandedSectionsProvider from './contexts/ExpandedSectionsProvider';
import getAvailableSectionNames from './getAvailableSectionNames';
import BulkActionsRow from './BulkActionsRow';

const cssVariable = (variable: string, value: string | number) => css`
  ${variable}: ${value};
`;

const ScrollContainer = styled.div<{
  $columnWidths: { [_attributeId: string]: number };
  $activeColId: string | null;
  $columnTransform: { [_attributeId: string]: string };
  $actionsHeaderWidth: number;
  $canScrollRight: boolean;
  $scrollContainerWidth: number;
  $tableMinWidth: number;
}>(
  ({
    $columnWidths,
    $activeColId,
    $columnTransform,
    $actionsHeaderWidth,
    $canScrollRight,
    $scrollContainerWidth,
    $tableMinWidth,
  }) => css`
    flex: 1 1 auto;
    min-height: 0;
    width: 100%;

    /* Scrolls horizontally when the columns are wider than the table, and vertically when the table is limited by the
       height of its parent. */
    overflow: auto;

    /* The actions column has no width, so it fills the remaining space. */
    ${Object.entries($columnWidths)
      .filter(([id]) => id !== ACTIONS_COL_ID)
      .map(([id, width]) => cssVariable(columnWidthVar(id), `${width}px`))}
    ${$tableMinWidth ? cssVariable(tableMinWidthVar, `${$tableMinWidth}px`) : ''}
    ${Object.entries($columnTransform).map(([id, transform]) => cssVariable(columnTransformVar(id), transform))}
    ${$actionsHeaderWidth ? cssVariable(actionsHeaderWidthVar, `${$actionsHeaderWidth}px`) : ''}
    ${$canScrollRight ? cssVariable(displayScrollRightIndicatorVar, 'block') : ''}
    ${$scrollContainerWidth ? cssVariable(scrollContainerWidthVar, `${$scrollContainerWidth}px`) : ''}
    ${
      $activeColId
        ? css`
            ${cssVariable(columnOpacityVar($activeColId), 0.4)}
            ${cssVariable(columnTransition(), 'transform 0.2s ease-in-out')}
          `
        : ''
    }
  `,
);

// The outer border of the table, around the scroll container and the footer. It's drawn here, not on the table, so it
// stays visible while the table scrolls horizontally. The table itself only draws the lines between rows and columns.
// The table fills the height of its parent, if the parent has one. Otherwise it's as high as its rows.
const TableRoot = styled.div`
  display: flex;
  flex: 1 1 auto;
  flex-direction: column;
  width: 100%;
  height: 100%;
  min-height: 0;
`;

const TableFrame = styled.div(
  ({ theme }) => css`
    display: flex;
    flex: 1 1 auto;
    flex-direction: column;
    min-height: 0;

    /* Never taller than the window, so the header and footer stay on screen while the rows scroll, also when the
       parent has no height. */
    max-height: 100vh;
    background-color: ${theme.colors.global.contentBackground};
    border: ${TABLE_BORDER_WIDTH}px solid ${theme.colors.table.row.divider};
    border-radius: var(--mantine-radius-md);

    /* Clips the header and footer backgrounds to the rounded corners. */
    overflow: hidden;
  `,
);

// Below the rows, e.g. for the page navigation. It doesn't scroll horizontally.
const TableFooter = styled.div(
  ({ theme }) => css`
    display: flex;
    flex: none;
    justify-content: center;
    padding: ${theme.spacings.xs} ${theme.spacings.sm};
    border-top: ${TABLE_BORDER_WIDTH}px solid ${theme.colors.table.row.divider};

    /* Both page navigations bring their own top margin and vertical padding for when they're below a list. Without
       them, the footer padding is the same above and below. */
    .pagination-wrapper > * {
      margin-top: 0;
      padding-top: 0;
      padding-bottom: 0;
    }
  `,
);

// No height, so the rows keep their height when the table is higher than its rows.
const InnerContainer = styled.div`
  position: relative;
  width: max(100%, var(${tableMinWidthVar}, 0px));
`;

const ScrollRightIndicator = styled.div`
  position: absolute;
  top: 0;
  bottom: 0;
  right: 0;
  width: ${CELL_PADDING_HORIZONTAL}px;
  pointer-events: none;
  z-index: 2;
`;

const ActionsRow = styled.div`
  display: flex;
  flex: none;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
  min-height: 22px;
  width: 100%;
`;

const LayoutConfigRow = styled.div`
  display: flex;
  align-items: center;
  gap: 5px;
`;

type Props<Entity extends EntityBase, Meta = unknown> = {
  /** Currently active sort */
  activeSort?: Sort;
  /** Currently active slicing column */
  activeSliceCol?: string;
  /**
   * The column ids are always snake case. By default, entity attributes are camel case.
   * This prop controls if the column ids need to be transformed to camel case to connect them with the entity attributes.
   */
  entityAttributesAreCamelCase: boolean;
  bulkSelection?: {
    /** Supported bulk actions */
    actions?: React.ReactNode;
    /** Callback which runs on selection change */
    onChangeSelection?: (selectedEntities: Array<Entity['id']>, data: Readonly<Array<Entity>>) => void;
    /** Initial selected items */
    initialSelection?: Array<Entity['id']>;
    isEntitySelectable?: (entity: Entity) => boolean;
  };
  /** List of all available columns. Column ids need to be snake case. */
  columnSchemas: Array<ColumnSchema>;
  /** Custom cell and header renderer for a column. Column ids need to be snake case. */
  columnRenderers?: ColumnRenderers<Entity, Meta>;
  defaultDisplayedColumns: Array<string>;
  defaultColumnOrder: Array<string>;
  /** The table data. */
  entities: ReadonlyArray<Entity>;
  /** show slice by action for columns if they support it via their schema **/
  enableSlicing?: boolean;
  /** Allows you to extend a row with additional information * */
  expandedSectionRenderers?: ExpandedSectionRenderers<Entity>;
  rowOverride?: RowOverride<Entity>;
  /** User layout preferences */
  layoutPreferences: {
    attributes?: ColumnPreferences;
    order?: Array<string>;
  };
  /** Function to handle update of user layout preferences */
  onLayoutPreferencesChange: ({
    attributes,
    order,
  }: {
    attributes?: ColumnPreferences;
    order?: Array<string>;
  }) => Promise<void>;
  onChangeSlicing: (sliceCol: string | undefined, slice?: string) => void;
  /** Function to handle sort changes */
  onSortChange: (newSort: Sort) => void;
  /** Function to handle page size changes */
  onPageSizeChange?: (newPageSize: number) => void;
  /** Function to handle layout preferences reset */
  onResetLayoutPreferences: () => Promise<unknown>;
  /** Active page size */
  pageSize?: number;
  appSection?: string;
  /** Actions for each row. */
  entityActions?: (entity: Entity) => React.ReactNode;
  /** Meta data. */
  meta?: Meta;
  /** Disable column reordering */
  noColumnReordering?: boolean;
  /** Disable page size select */
  noPageSizeSelect?: boolean;
  /** Content below the rows, inside the table border, e.g. the page navigation of `PaginatedList`. */
  footer?: React.ReactNode;
};

/**
 * Flexible data table component which allows defining custom column renderers.
 */
const EntityDataTable = <Entity extends EntityBase, Meta = unknown>({
  activeSort = undefined,
  activeSliceCol = undefined,
  bulkSelection: { actions, onChangeSelection, initialSelection, isEntitySelectable } = {},
  columnRenderers: customColumnRenderers = undefined,
  columnSchemas,
  defaultColumnOrder,
  defaultDisplayedColumns,
  entities,
  entityActions = undefined,
  entityAttributesAreCamelCase,
  enableSlicing = false,
  expandedSectionRenderers = undefined,
  rowOverride = undefined,
  layoutPreferences,
  meta = undefined,
  onChangeSlicing,
  onLayoutPreferencesChange,
  onPageSizeChange = undefined,
  onResetLayoutPreferences,
  onSortChange,
  pageSize = undefined,
  appSection = undefined,
  noColumnReordering = false,
  noPageSizeSelect = false,
  footer = undefined,
}: Props<Entity, Meta>) => {
  const [selectedEntities, setSelectedEntities] = useState<Array<Entity['id']>>(initialSelection ?? []);
  const hasRowActions = typeof entityActions === 'function';
  const displayBulkAction = !!actions;
  const displayBulkSelectCol = typeof onChangeSelection === 'function' || displayBulkAction;
  const displayRowExpandCol = Object.keys(expandedSectionRenderers ?? {}).length > 0;
  const getDefaultExpandedSection = (entityId: string) => {
    const entity = entities.find(({ id }) => id === entityId);

    return entity ? getAvailableSectionNames(expandedSectionRenderers, entity)[0] : undefined;
  };
  const displayPageSizeSelect = typeof onPageSizeChange === 'function';
  const authorizedColumnSchemas = useAuthorizedColumnSchemas(columnSchemas);
  const columnRenderersByAttribute = useColumnRenderers<Entity, Meta>(authorizedColumnSchemas, customColumnRenderers);
  const { headerMinWidths, handleHeaderSectionResize } = useHeaderMinWidths();
  const scrollContainerRef = useRef<HTMLDivElement>(null);
  const tableFrameRef = useRef<HTMLDivElement>(null);
  useStableTableHeight(tableFrameRef, entities, pageSize);
  const scrolledToRightIndicator = useRef<HTMLDivElement>();
  const scrolledToRight = useIntersectionObserver(scrolledToRightIndicator, {
    root: scrollContainerRef,
    threshold: 0.9,
    initialIsIntersecting: true,
  });

  const {
    setInternalAttributeColumnOrder,
    setInternalColumnWidthPreferences,
    internalColumnWidthPreferences,
    internalAttributeColumnOrder,
  } = useInternalLayoutPreferences({ layoutPreferences, defaultColumnOrder });

  const columnOrder = useVisibleColumnOrder(
    layoutPreferences?.attributes,
    internalAttributeColumnOrder,
    defaultDisplayedColumns,
    displayBulkSelectCol,
    displayRowExpandCol,
  );

  const {
    columnWidths,
    handleActionsWidthChange,
    tableIsCompressed,
    actionsColMinWidth,
    scrollContainerWidth,
    tableMinWidth,
  } = useElementWidths<Entity, Meta>({
    columnRenderersByAttribute,
    columnSchemas: authorizedColumnSchemas,
    columnWidthPreferences: internalColumnWidthPreferences,
    displayBulkSelectCol,
    displayRowExpandCol,
    entities,
    hasRowActions,
    headerMinWidths,
    scrollContainerRef,
    visibleColumns: columnOrder,
  });

  const columnDefinitions = useColumnDefinitions<Entity, Meta>({
    actionsColMinWidth,
    columnRenderersByAttribute,
    columnSchemas: authorizedColumnSchemas,
    columnWidths,
    displayBulkSelectCol,
    enableSlicing,
    entityActions,
    expandedSectionRenderers,
    entityAttributesAreCamelCase,
    hasRowActions,
    meta,
    onActionsWidthChange: handleActionsWidthChange,
    onChangeSlicing,
    onHeaderSectionResize: handleHeaderSectionResize,
    appSection,
  });

  const table = useTable<Entity>({
    columnOrder,
    columnWidths,
    columnDefinitions,
    defaultColumnOrder,
    displayBulkSelectCol,
    entities,
    headerMinWidths,
    internalColumnWidthPreferences,
    isEntitySelectable,
    layoutPreferences,
    onChangeSelection,
    onLayoutPreferencesChange,
    onSortChange,
    selectedEntities,
    setInternalAttributeColumnOrder,
    setInternalColumnWidthPreferences,
    setSelectedEntities,
    sort: activeSort,
  });

  // The table instance is stable, so the header groups need to be rebuilt explicitly when the columns change.
  // eslint-disable-next-line react-hooks/exhaustive-deps
  const headerGroups = useMemo(() => table.getHeaderGroups(), [columnOrder, columnDefinitions]);

  const hasColumnLayoutPreferences =
    Object.keys(layoutPreferences?.attributes ?? {}).length > 0 || (layoutPreferences?.order?.length ?? 0) > 0;

  const resetLayoutPreferences = useCallback(() => {
    onResetLayoutPreferences().then(() => {
      setInternalAttributeColumnOrder(defaultColumnOrder);
      setInternalColumnWidthPreferences({});
    });
  }, [
    defaultColumnOrder,
    onResetLayoutPreferences,
    setInternalAttributeColumnOrder,
    setInternalColumnWidthPreferences,
  ]);

  return (
    <MetaDataProvider<Meta> meta={meta}>
      <SelectedEntitiesProvider<Entity>
        table={table}
        selectedEntities={selectedEntities}
        isSomeRowsSelected={table.getIsSomeRowsSelected()}
        isAllRowsSelected={table.getIsAllRowsSelected()}>
        <ActiveSliceColContext.Provider value={activeSliceCol}>
          <ExpandedSectionsProvider getDefaultSection={getDefaultExpandedSection}>
            <TableRoot className={ENTITY_DATA_TABLE_CLASS}>
              <ActionsRow>
                <div>{displayBulkAction && <BulkActionsRow bulkActions={actions} />}</div>
                {noColumnReordering && noPageSizeSelect ? null : (
                  <LayoutConfigRow>
                    Show
                    {/* Separate buttons, spacings.sm apart. */}
                    <ButtonToolbar>
                      {displayPageSizeSelect && !noPageSizeSelect && (
                        <PageSizeSelect pageSize={pageSize} showLabel={false} onChange={onPageSizeChange} />
                      )}
                      {!noColumnReordering && (
                        <ColumnsVisibilitySelect<Entity>
                          table={table}
                          onResetLayoutPreferences={resetLayoutPreferences}
                          hasColumnLayoutPreferences={hasColumnLayoutPreferences}
                        />
                      )}
                    </ButtonToolbar>
                  </LayoutConfigRow>
                )}
              </ActionsRow>
              <TableDndProvider table={table}>
                <DndStylesContext.Consumer>
                  {({ activeColId, columnTransform }) => (
                    <TableFrame ref={tableFrameRef}>
                      <ScrollContainer
                        id="scroll-container"
                        ref={scrollContainerRef}
                        $actionsHeaderWidth={actionsColMinWidth}
                        $activeColId={activeColId}
                        $columnTransform={columnTransform}
                        $columnWidths={columnWidths}
                        $canScrollRight={!scrolledToRight && tableIsCompressed}
                        $scrollContainerWidth={scrollContainerWidth}
                        $tableMinWidth={tableMinWidth}>
                        <InnerContainer>
                          <Table<Entity>
                            columnWidths={columnWidths}
                            expandedSectionRenderers={expandedSectionRenderers}
                            headerGroups={headerGroups}
                            rowOverride={rowOverride}
                            rows={table.getRowModel().rows}
                          />
                          <ScrollRightIndicator ref={scrolledToRightIndicator} />
                        </InnerContainer>
                      </ScrollContainer>
                      {footer && <TableFooter>{footer}</TableFooter>}
                    </TableFrame>
                  )}
                </DndStylesContext.Consumer>
              </TableDndProvider>
            </TableRoot>
          </ExpandedSectionsProvider>
        </ActiveSliceColContext.Provider>
      </SelectedEntitiesProvider>
    </MetaDataProvider>
  );
};

export type { Props as EntityDataTableProps };

export default EntityDataTable;
