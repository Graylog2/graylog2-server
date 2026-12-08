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
type AggregationResultLike = { rows?: unknown; total?: unknown };

const isRecord = (value: unknown): value is Record<string, unknown> => typeof value === 'object' && value !== null;

const isEmptyAggregationEntry = (entry: unknown) => {
  if (!isRecord(entry)) {
    return false;
  }

  const { rows, total } = entry as AggregationResultLike;
  const hasNoRows = !Array.isArray(rows) || rows.length === 0;

  return total === 0 || hasNoRows;
};

export const isEmptyAggregationResult = (data: unknown): boolean => {
  if (!isRecord(data)) {
    return false;
  }

  const results = Object.values(data);

  return results.length > 0 && results.every(isEmptyAggregationEntry);
};

export const isEmptyMessagesResult = (data: unknown): boolean => isRecord(data) && data.total === 0;

export const isEmptyEventsResult = (data: unknown): boolean => isRecord(data) && data.totalResults === 0;
