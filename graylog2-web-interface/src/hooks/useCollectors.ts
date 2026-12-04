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
import merge from 'lodash/merge';
import { useQuery } from '@tanstack/react-query';

import { SidecarCollectors } from '@graylog/server-api';

import UserNotification from 'util/UserNotification';
import type { Collector, CollectorRequest } from 'components/sidecars/types';

export const COLLECTORS_QUERY_KEY = ['collectors'] as const;

type ListResponse = {
  collectors: Array<Collector>;
  query?: string;
  total: number;
  pagination: {
    page: number;
    per_page: number;
    total: number;
  };
};

type PaginatedCollectorsState = {
  paginatedCollectors: Array<Collector>;
  query: string;
  total: number;
  pagination: {
    page: number;
    pageSize: number;
    total: number;
  };
};

const _fetch = ({ query, page, pageSize }: { query?: string; page?: number; pageSize?: number }) =>
  SidecarCollectors.listSummary(undefined, page, pageSize, query);

export const fetchCollectorsAll = (): Promise<{ collectors: Array<Collector> }> => {
  const promise = _fetch({ pageSize: 0 });

  promise.catch((error) => {
    UserNotification.error(`Fetching collectors failed with status: ${error}`, 'Could not retrieve collectors');
  });

  return promise;
};

export const fetchCollectorsPaginated = ({
  query = '',
  page = 1,
  pageSize = 10,
}: {
  query?: string;
  page?: number;
  pageSize?: number;
}): Promise<ListResponse> => {
  const promise = _fetch({ query, page, pageSize });

  promise.catch((error) => {
    UserNotification.error(`Fetching collectors failed with status: ${error}`, 'Could not retrieve collectors');
  });

  return promise;
};

export const fetchCollector = (collectorId: string): Promise<Collector> => {
  const promise = SidecarCollectors.getCollector(collectorId);

  promise.catch((error) => {
    let errorMessage = `Fetching Collector failed with status: ${error}`;

    if (error.status === 404) {
      errorMessage = `Unable to find a collector with ID <${collectorId}>, please ensure it was not deleted.`;
    }

    UserNotification.error(errorMessage, 'Could not retrieve Collector');
  });

  return promise;
};

export const createCollector = (collector: CollectorRequest): Promise<unknown> => {
  const promise = SidecarCollectors.createCollector(collector);

  promise.then(
    () => UserNotification.success('', 'Collector successfully created'),
    (error) => {
      UserNotification.error(`Fetching collectors failed with status: ${error}`, 'Could not retrieve collectors');
    },
  );

  return promise;
};

export const updateCollector = (collector: CollectorRequest): Promise<unknown> => {
  const promise = SidecarCollectors.updateCollector(collector.id, collector);

  promise.then(
    () => UserNotification.success('', 'Collector successfully updated'),
    (error) => {
      UserNotification.error(`Fetching collectors failed with status: ${error}`, 'Could not retrieve collectors');
    },
  );

  return promise;
};

export const deleteCollector = (collector: Collector): Promise<unknown> => {
  const promise = SidecarCollectors.deleteCollector(collector.id);

  promise.then(
    () => UserNotification.success('', `Collector "${collector.name}" successfully deleted`),
    (error) => {
      UserNotification.error(
        `Deleting Collector failed: ${error.status === 400 ? error.responseMessage : error.message}`,
        `Could not delete Collector "${collector.name}"`,
      );
    },
  );

  return promise;
};

export const copyCollector = (collectorId: string, name: string): Promise<unknown> => {
  const promise = SidecarCollectors.copyCollector(collectorId, name);

  promise.then(
    () => UserNotification.success('', `Collector "${name}" successfully copied`),
    (error) => {
      UserNotification.error(
        `Saving collector "${name}" failed with status: ${error.message}`,
        'Could not save Collector',
      );
    },
  );

  return promise;
};

export const validateCollector = (collector: Collector) => {
  const payload = merge(
    {
      id: ' ',
      service_type: 'exec',
      executable_path: ' ',
      default_template: ' ',
    },
    collector,
  );

  const promise = SidecarCollectors.validateCollector(payload);

  promise.then(
    (response) => response,
    (error) =>
      UserNotification.error(
        `Validating collector "${payload.name}" failed with status: ${error.message}`,
        'Could not validate collector',
      ),
  );

  return promise;
};

export const useCollectorsAll = () =>
  useQuery({
    queryKey: [...COLLECTORS_QUERY_KEY, 'all'],
    queryFn: fetchCollectorsAll,
    select: (response) => response.collectors,
  });

export const useCollectorsPaginated = ({
  query = '',
  page = 1,
  pageSize = 10,
}: {
  query?: string;
  page?: number;
  pageSize?: number;
}) =>
  useQuery({
    queryKey: [...COLLECTORS_QUERY_KEY, 'paginated', { query, page, pageSize }],
    queryFn: () => fetchCollectorsPaginated({ query, page, pageSize }),
    select: (response): PaginatedCollectorsState => ({
      paginatedCollectors: response.collectors,
      query: response.query,
      pagination: {
        page: response.pagination.page,
        pageSize: response.pagination.per_page,
        total: response.pagination.total,
      },
      total: response.total,
    }),
  });
