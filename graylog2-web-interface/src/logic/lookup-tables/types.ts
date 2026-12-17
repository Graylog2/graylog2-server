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
import type { SystemLookup } from '@graylog/server-api';

export type GenericEntityType = {
  id?: string | null;
  title: string;
  description?: string | null;
  name: string;
  content_pack?: string | null;
  _scope?: string;
};

export type LookupTableCacheConfig = {
  type: string;
  max_size?: number;
  expire_after_access?: number;
  expire_after_access_unit?:
    | 'NANOSECONDS'
    | 'MICROSECONDS'
    | 'MILLISECONDS'
    | 'SECONDS'
    | 'MINUTES'
    | 'HOURS'
    | 'DAYS'
    | null;
  expire_after_write?: number;
  expire_after_write_unit?:
    | 'NANOSECONDS'
    | 'MICROSECONDS'
    | 'MILLISECONDS'
    | 'SECONDS'
    | 'MINUTES'
    | 'HOURS'
    | 'DAYS'
    | null;
  ignore_null?: boolean;
  ttl_empty?: number;
  ttl_empty_unit?: 'NANOSECONDS' | 'MICROSECONDS' | 'MILLISECONDS' | 'SECONDS' | 'MINUTES' | 'HOURS' | 'DAYS' | null;
};

export type LookupTableCache = Omit<Parameters<typeof SystemLookup.createCache>[0], 'config'> & {
  config: LookupTableCacheConfig;
};

export type LookupTableDataAdapterConfig = {
  type: string;
  path?: string;
  override_type?: string;
  separator?: string;
  quotechar?: string;
  key_column?: string;
  value_column?: string;
  check_interval?: number;
  multi_value_lookup?: boolean;
  case_insensitive_lookup?: boolean;
  cidr_lookup?: boolean;
  user_passwd?: {
    is_set?: boolean;
    keep_value?: boolean;
  };
};

export type LookupTableAdapter = Omit<Parameters<typeof SystemLookup.createAdapter>[0], 'config'> & {
  config: LookupTableDataAdapterConfig;
};

export type LookupTable = Parameters<typeof SystemLookup.createTable>[0];

export type validationErrorsType = { name?: string; message?: string };

export type PaginationType = {
  count: number;
  total: number;
  page: number;
  per_page: number;
  query?: string;
};
