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
import { useCallback, useContext, useMemo, useState } from 'react';
import * as Immutable from 'immutable';
import isEqual from 'lodash/isEqual';
import uniqWith from 'lodash/uniqWith';
import type { OrderedMap } from 'immutable';
import { FormikContext } from 'formik';
import styled, { css } from 'styled-components';

import expandRows from 'views/logic/ExpandRows';
import { defaultCompare } from 'logic/DefaultCompare';
import type { Leaf, NonLeaf, Row, Rows } from 'views/logic/searchtypes/pivot/PivotHandler';
import type { Events } from 'views/logic/searchtypes/events/EventHandler';
import type SortConfig from 'views/logic/aggregationbuilder/SortConfig';
import WidgetContext from 'views/components/contexts/WidgetContext';
import DataTableVisualizationConfig from 'views/logic/aggregationbuilder/visualizations/DataTableVisualizationConfig';
import useViewsDispatch from 'views/stores/useViewsDispatch';
import { updateWidgetConfig } from 'views/logic/slices/widgetActions';
import useWidgetUnits from 'views/components/visualizations/hooks/useWidgetUnits';
import { ValuesType } from 'views/logic/aggregationbuilder/Pivot';
import { useIsInteractiveMode } from 'views/components/contexts/InteractiveContext';

import TableHead from './TableHead';
import DataTableEntry from './DataTableEntry';
import MessagesTable from './MessagesTable';
import deduplicateValues from './DeduplicateValues';
import Headers from './Headers';
import styles from './DataTable.css';
import SelectedRowsActions from './SelectedRowsActions';
import DataTableSelectedEntitiesProvider from './DataTableSelectedEntitiesProvider';
import { rowSelectionKey } from './rowSelection';

import useReportRenderComplete from '../widgets/useReportRenderComplete';
import type { VisualizationComponentProps } from '../aggregationbuilder/AggregationBuilder';
import { makeVisualization, retrieveChartData } from '../aggregationbuilder/AggregationBuilder';

type Props = VisualizationComponentProps & {
  bordered?: boolean;
  borderedHeader?: boolean;
  condensed?: boolean;
  data: { [key: string]: Rows } & { events?: Events };
  setLoadingState: (loading: boolean) => void;
  stickyHeader?: boolean;
  striped?: boolean;
};

type StickyColumn = {
  index: number;
  column: string;
  leftMargin: number;
};

const getPinnedColumnStyles = (tag: 'th' | 'td', stickyLeftMarginsByColumnIndex: Array<StickyColumn>) => css`
  ${stickyLeftMarginsByColumnIndex.map(
    ({ index, leftMargin }) => css`
      & ${tag}:nth-child(${index + 1}) {
        position: sticky !important;
        left: ${leftMargin}px;
        z-index: 1;
      }
    `,
  )}
`;

const THead = styled(TableHead)<{
  $stickyLeftMarginsByColumnIndex: Array<StickyColumn>;
}>(
  ({ $stickyLeftMarginsByColumnIndex }) => css`
    & tr.pivot-header-row {
      ${getPinnedColumnStyles('th', $stickyLeftMarginsByColumnIndex)}
    }
  `,
);

const TBody = styled.tbody<{
  $stickyLeftMarginsByColumnIndex: Array<StickyColumn>;
}>(
  ({ $stickyLeftMarginsByColumnIndex }) => css`
    & tr {
      ${getPinnedColumnStyles('td', $stickyLeftMarginsByColumnIndex)}
    }
  `,
);

const _compareArray = (ary1, ary2) => {
  if (ary1 === undefined) {
    if (ary2 === undefined) {
      return 0;
    }

    return -1;
  }

  if (ary1.length > ary2.length) {
    return 1;
  }

  if (ary1.length < ary2.length) {
    return -1;
  }

  const diffIdx = ary1.findIndex((v, idx) => defaultCompare(v, ary2[idx]) !== 0);

  if (diffIdx === -1) {
    return 0;
  }

  return defaultCompare(ary1[diffIdx], ary2[diffIdx]);
};

const hasValues = (row: Row): row is Leaf | NonLeaf => row.source === 'leaf' || row.source === 'non-leaf';

const _extractColumnPivotValues = (rows: Rows): Array<Array<string>> => {
  const uniqRows = uniqWith(
    rows
      .filter(hasValues)
      .flatMap(({ values }) => values)
      .filter((value) => !('rollup' in value && value.rollup))
      .map(({ key }) => key.slice(0, -1)),
    isEqual,
  );

  return Immutable.List<Array<string>>(uniqRows).sort(_compareArray).toArray();
};

const DataTable = ({
  bordered = false,
  borderedHeader = true,
  condensed = true,
  config,
  data,
  editing,
  fields,
  setLoadingState,
  stickyHeader = true,
  striped = true,
}: Props) => {
  const formContext = useContext(FormikContext);
  useReportRenderComplete();
  const widget = useContext(WidgetContext);
  const [rowPivotColumnsWidth, setRowPivotColumnsWidth] = useState<{ [key: string]: number }>({});
  const dispatch = useViewsDispatch();

  const onSetColumnsWidth = useCallback(
    ({ field, offsetWidth }: { field: string; offsetWidth: number }) => {
      setRowPivotColumnsWidth((cur) => {
        const copy = { ...cur };
        copy[field] = offsetWidth;

        return copy;
      });
    },
    [setRowPivotColumnsWidth],
  );
  const _onSortChange = useCallback(
    (newSort: Array<SortConfig>) => {
      const dirty = formContext?.dirty;
      const updateWidget = () => dispatch(updateWidgetConfig(widget?.id, config.toBuilder().sort(newSort).build()));

      if (!editing || (editing && !dirty)) {
        return updateWidget();
      }

      // eslint-disable-next-line no-alert
      if (window.confirm('You have unsaved changes in configuration form. This action will rollback them')) {
        return updateWidget();
      }

      return Promise.reject();
    },
    [formContext?.dirty, editing, dispatch, widget?.id, config],
  );

  const togglePin = useCallback(
    (field: string) => {
      const dirty = formContext?.dirty;

      const updateWidget = () => {
        const curVisualizationConfig =
          widget?.config.visualizationConfig ?? DataTableVisualizationConfig.create([]).toBuilder().build();
        const pinnedColumns = curVisualizationConfig?.pinnedColumns?.has(field)
          ? curVisualizationConfig.pinnedColumns.delete(field)
          : curVisualizationConfig.pinnedColumns.add(field);

        return dispatch(
          updateWidgetConfig(
            widget?.id,
            widget?.config
              .toBuilder()
              .visualizationConfig(curVisualizationConfig.toBuilder().pinnedColumns(pinnedColumns.toJS()).build())
              .build(),
          ),
        );
      };

      if (!editing || (editing && !dirty)) {
        return updateWidget();
      }

      // eslint-disable-next-line no-alert
      if (window.confirm('You have unsaved changes in configuration form. This action will rollback them')) {
        return updateWidget();
      }

      return Promise.reject();
    },
    [formContext?.dirty, editing, widget?.config, widget?.id, dispatch],
  );

  const { columnPivots, rowPivots, series, rollupForBackendQuery: rollup, visualizationConfig } = config;
  const showRowNumbers = (visualizationConfig as DataTableVisualizationConfig)?.showRowNumbers ?? true;
  const widgetUnits = useWidgetUnits(config);

  const rows = retrieveChartData(data) ?? [];

  const rowFieldNames = rowPivots.flatMap((pivot) => pivot.fields);
  const columnFieldNames = columnPivots.flatMap((pivot) => pivot.fields);

  const seriesToMerge = rollup ? series : [];
  const effectiveFields = Immutable.OrderedSet(rowFieldNames.map((field) => ({ field, source: field }))).merge(
    seriesToMerge.map((s) => ({ field: s.effectiveName, source: s.function })),
  );

  const expandedRows = expandRows(
    rowFieldNames.slice(),
    columnFieldNames.slice(),
    rows.filter((r): r is Leaf => r.source === 'leaf'),
  );

  const interactive = useIsInteractiveMode();
  // Only value pivots can be filtered by exact values; time pivot keys are bucket starts, not field values.
  const selectableFields = interactive
    ? rowPivots.filter((pivot) => pivot.type === ValuesType).flatMap((pivot) => pivot.fields)
    : [];
  const selectableRowIds =
    selectableFields.length > 0 ? expandedRows.map((row) => rowSelectionKey(row, rowFieldNames)) : undefined;
  const selectionColumnOffset = selectableRowIds ? 1 : 0;

  const actualColumnPivotFields = _extractColumnPivotValues(rows);
  const pinnedColumns: Immutable.Set<string> = useMemo(
    () => widget?.config?.visualizationConfig?.pinnedColumns ?? Immutable.Set(),
    [widget?.config?.visualizationConfig?.pinnedColumns],
  );

  const stickyLeftMarginsByColumnIndex = useMemo(() => {
    let prev = 0;
    const res = [];
    const lineNumberOffset =
      (widget?.config?.visualizationConfig?.showRowNumbers === false ? 0 : 1) + selectionColumnOffset;

    const rowPivotsFields = rowPivots.flatMap((rowPivot) => rowPivot.fields ?? []);

    rowPivotsFields.forEach((field, index) => {
      if (pinnedColumns.has(field)) {
        const column = field;
        res.push({ index: index + lineNumberOffset, column, leftMargin: prev });
        prev += rowPivotColumnsWidth[field];
      }
    });

    series.forEach((row, index) => {
      if (pinnedColumns.has(row.function)) {
        const column = row.function;
        res.push({ index: index + rowPivots.length + lineNumberOffset, column, leftMargin: prev });
        prev += rowPivotColumnsWidth[row.function];
      }
    });

    return res;
  }, [
    widget?.config?.visualizationConfig?.showRowNumbers,
    selectionColumnOffset,
    rowPivots,
    series,
    pinnedColumns,
    rowPivotColumnsWidth,
  ]);
  const pinnedColumnIndexes = useMemo(
    () => new Set(stickyLeftMarginsByColumnIndex.map(({ index }) => index)),
    [stickyLeftMarginsByColumnIndex],
  );

  const formattedRows = deduplicateValues(expandedRows, rowFieldNames).map((reducedItem, idx) => {
    const valuePath = rowFieldNames.map((pivotField) => ({ [pivotField]: expandedRows[idx][pivotField] }));
    const key = `datatableentry-${idx}`;

    return (
      <DataTableEntry
        index={idx + 1}
        key={key}
        fields={effectiveFields}
        item={reducedItem}
        valuePath={valuePath}
        columnPivots={columnFieldNames}
        columnPivotValues={actualColumnPivotFields}
        types={fields}
        series={series}
        showRowNumbers={showRowNumbers}
        units={widgetUnits}
        pinnedColumnIndexes={pinnedColumnIndexes}
        striped={striped}
        selectionRowId={selectableRowIds?.[idx]}
      />
    );
  });

  const sortConfigMap = useMemo<OrderedMap<string, SortConfig>>(
    () => Immutable.OrderedMap(config.sort.map((sort) => [sort.field, sort])),
    [config],
  );

  return (
    <DataTableSelectedEntitiesProvider rowIds={selectableRowIds ?? []}>
      <div className={styles.container}>
        {selectableRowIds && (
          <SelectedRowsActions selectableFields={selectableFields} rowFieldNames={rowFieldNames} types={fields} />
        )}
        <div className={styles.scrollContainer}>
          <MessagesTable striped={striped} bordered={bordered} stickyHeader={stickyHeader} condensed={condensed}>
            <THead $stickyLeftMarginsByColumnIndex={stickyLeftMarginsByColumnIndex}>
              <Headers
                actualColumnPivotFields={actualColumnPivotFields}
                borderedHeader={borderedHeader}
                columnPivots={columnPivots}
                fields={fields}
                rollup={rollup}
                rowPivots={rowPivots}
                series={series}
                onSortChange={_onSortChange}
                sortConfigMap={sortConfigMap}
                onSetColumnsWidth={onSetColumnsWidth}
                setLoadingState={setLoadingState}
                pinnedColumns={pinnedColumns}
                pinnedColumnIndexes={pinnedColumnIndexes}
                togglePin={togglePin}
                showRowNumbers={showRowNumbers}
                selectableRowIds={selectableRowIds}
              />
            </THead>
            <TBody $stickyLeftMarginsByColumnIndex={stickyLeftMarginsByColumnIndex}>{formattedRows}</TBody>
          </MessagesTable>
        </div>
      </div>
    </DataTableSelectedEntitiesProvider>
  );
};

const ConnectedDataTable = makeVisualization(DataTable, 'table');

export default ConnectedDataTable;
