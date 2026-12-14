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
import { useEffect, useMemo, useCallback, useState } from 'react';

import IfInteractive from 'views/components/dashboard/IfInteractive';
import usePaginationQueryParameter, { DEFAULT_PAGE_SIZES } from 'hooks/usePaginationQueryParameter';

import Pagination from './Pagination';
import CompactPagination from './CompactPagination';
import PageSizeSelect from './PageSizeSelect';

export const INITIAL_PAGE = 1;

type Props = {
  /**
   * The list. Pass a function to place the page navigation yourself, e.g. in the footer of an `EntityDataTable`. It
   * receives the navigation, or `undefined` when there is only one page, and the list doesn't render it below.
   */
  children: React.ReactNode | ((payload: { pagination: React.ReactNode | undefined }) => React.ReactNode);
  className?: string;
  compactPagination?: boolean;
  hideFirstAndLastPageLinks?: boolean;
  hidePreviousAndNextPageLinks?: boolean;
  onChange?: (currentPage: number, pageSize: number) => void;
  pageSizes?: Array<number>;
  showPageSizeSelect?: boolean;
  totalItems: number;
  enforcePageBounds?: boolean;
};

const ListBase = ({
  children,
  className,
  compactPagination,
  currentPage,
  currentPageSize,
  hideFirstAndLastPageLinks,
  hidePreviousAndNextPageLinks,
  onChange,
  pageSizes,
  setPagination,
  showPageSizeSelect,
  totalItems,
  enforcePageBounds,
}: Required<Props> & {
  currentPageSize: number;
  currentPage: number;
  setPagination: (newPagination: { page: number; pageSize: number }) => void;
}) => {
  const numberPages = useMemo(
    () => (currentPageSize > 0 ? Math.ceil(totalItems / currentPageSize) : 0),
    [currentPageSize, totalItems],
  );

  const _onChangePageSize = useCallback(
    (newPageSize: number) => {
      setPagination({ page: INITIAL_PAGE, pageSize: newPageSize });
      if (onChange) onChange(INITIAL_PAGE, newPageSize);
    },
    [onChange, setPagination],
  );

  const _onChangePage = useCallback(
    (pageNum: number) => {
      setPagination({ page: pageNum, pageSize: currentPageSize });
      if (onChange) onChange(pageNum, currentPageSize);
    },
    [setPagination, currentPageSize, onChange],
  );

  useEffect(() => {
    if (enforcePageBounds && numberPages > 0 && currentPage > numberPages) {
      _onChangePage(numberPages);
    }
  }, [enforcePageBounds, currentPage, numberPages, _onChangePage]);

  const pagination = (
    <IfInteractive>
      <div className={`text-center pagination-wrapper ${className ?? ''}`}>
        {compactPagination ? (
          <CompactPagination totalPages={numberPages} currentPage={currentPage} onChange={_onChangePage} />
        ) : (
          <Pagination
            warnIfPageOutOfBounds={false}
            totalPages={numberPages}
            currentPage={currentPage}
            hidePreviousAndNextPageLinks={hidePreviousAndNextPageLinks}
            hideFirstAndLastPageLinks={hideFirstAndLastPageLinks}
            onChange={_onChangePage}
          />
        )}
      </div>
    </IfInteractive>
  );

  return (
    <>
      {showPageSizeSelect && (
        <PageSizeSelect
          pageSizes={pageSizes}
          pageSize={currentPageSize}
          showLabel
          onChange={_onChangePageSize}
          className="pull-right"
        />
      )}

      {typeof children === 'function' ? (
        // Both page navigations render nothing for a single page.
        children({ pagination: numberPages > 1 ? pagination : undefined })
      ) : (
        <>
          {children}
          {pagination}
        </>
      )}
    </>
  );
};

const ListBasedOnQueryParams = ({ pageSizes, ...props }: Required<Props> & { pageSize: number }) => {
  const {
    page: currentPage,
    pageSize: currentPageSize,
    setPagination,
  } = usePaginationQueryParameter(pageSizes, props.pageSize, props.showPageSizeSelect);

  return (
    <ListBase
      {...props}
      currentPage={currentPage}
      currentPageSize={currentPageSize}
      setPagination={setPagination}
      pageSizes={pageSizes}
    />
  );
};

const ListWithOwnState = ({
  activePage,
  pageSize: propPageSize,
  ...props
}: Required<Props> & { activePage: number; pageSize: number }) => {
  const [currentPage, setCurrentPage] = useState<number>(Math.max(activePage, INITIAL_PAGE));
  const [currentPageSize, setCurrentPageSize] = useState<number>(propPageSize);
  const [prevActivePage, setPrevActivePage] = useState<number>(activePage);
  const [prevPropPageSize, setPrevPropPageSize] = useState<number>(propPageSize);

  if (activePage !== prevActivePage) {
    setPrevActivePage(activePage);

    if (activePage > 0) {
      setCurrentPage(activePage);
    }
  }

  if (propPageSize !== prevPropPageSize) {
    setPrevPropPageSize(propPageSize);
    setCurrentPageSize(propPageSize);
  }

  const setPagination = useCallback(({ page, pageSize }) => {
    setCurrentPageSize(pageSize);
    setCurrentPage(page);
  }, []);

  return (
    <ListBase {...props} currentPage={currentPage} currentPageSize={currentPageSize} setPagination={setPagination} />
  );
};

/**
 * Wrapper component around an element that renders pagination
 * controls and provides a callback when the page or page size change.
 * You still need to fetch or filter the data yourself to ensure that
 * the selected page is displayed on screen.
 */
const PaginatedList = ({
  activePage = 1,
  children,
  className = undefined,
  compactPagination = false,
  hideFirstAndLastPageLinks = false,
  hidePreviousAndNextPageLinks = false,
  onChange = undefined,
  pageSize = DEFAULT_PAGE_SIZES[0],
  pageSizes = DEFAULT_PAGE_SIZES,
  showPageSizeSelect = true,
  totalItems,
  useQueryParameter = true,
  enforcePageBounds = true,
}: Props & {
  activePage?: number;
  pageSize?: number;
  useQueryParameter?: boolean;
}) => {
  const baseProps = {
    enforcePageBounds: enforcePageBounds,
    className: className,
    compactPagination: compactPagination,
    hideFirstAndLastPageLinks: hideFirstAndLastPageLinks,
    hidePreviousAndNextPageLinks: hidePreviousAndNextPageLinks,
    onChange: onChange,
    pageSizes: pageSizes,
    pageSize: pageSize,
    showPageSizeSelect: showPageSizeSelect,
    totalItems: totalItems,
  };

  if (useQueryParameter) {
    return <ListBasedOnQueryParams {...baseProps}>{children}</ListBasedOnQueryParams>;
  }

  return (
    <ListWithOwnState {...baseProps} activePage={activePage}>
      {children}
    </ListWithOwnState>
  );
};

export default PaginatedList;
