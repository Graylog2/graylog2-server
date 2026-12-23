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
import type { EncryptedFieldValue } from 'components/configurationforms/types';

export type ApiTokenValue = EncryptedFieldValue<string>;

export type BitdefenderIntelConfig = {
  type: string;
  indicator: string;
  api_token?: ApiTokenValue;
  api_url: string;
  http_user_agent: string;
  http_connect_timeout: number;
  http_read_timeout: number;
};

export type BitdefenderIpBlocklistConfig = {
  type: string;
  api_token?: ApiTokenValue;
  api_url: string;
  min_reputation_score: number;
  refresh_interval: number;
  http_user_agent: string;
  http_connect_timeout: number;
  http_read_timeout: number;
};

export const BITDEFENDER_INDICATORS = [
  { label: 'IP address', value: 'ip' },
  { label: 'Domain', value: 'domain' },
  { label: 'URL', value: 'url' },
  { label: 'File hash (MD5, SHA-1, SHA-256)', value: 'file' },
  { label: 'CVE', value: 'cve' },
];

/**
 * The server returns encrypted values as `{ is_set: boolean }`. Before editing, convert that into the
 * `keep_value` marker, so an unchanged token is preserved when the configuration is saved.
 */
export const prepareBitdefenderConfig = (config: Record<string, unknown>): Record<string, unknown> => {
  const apiToken = config.api_token as ApiTokenValue | undefined;

  if (apiToken && 'is_set' in apiToken) {
    return {
      ...config,
      api_token: apiToken.is_set ? { keep_value: true } : { set_value: '' },
    };
  }

  return config;
};

export const apiTokenFromInput = (typedToken: string): ApiTokenValue =>
  typedToken === '' ? { delete_value: true } : { set_value: typedToken };

export const isApiTokenSet = (apiToken: ApiTokenValue | undefined) =>
  !!(apiToken?.is_set || apiToken?.keep_value || apiToken?.set_value);
