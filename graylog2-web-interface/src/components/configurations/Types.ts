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
export type Url = {
  id: string;
  value: string;
  title: string;
  type: 'literal' | 'regex';
};

export type AllowListConfig = {
  entries: Array<Url>;
  disabled: boolean;
};

export type PermissionsConfigType = {
  allow_sharing_with_everyone: boolean;
  allow_sharing_with_users: boolean;
};

export type PasswordComplexityConfigType = {
  min_length: number;
  require_uppercase: boolean;
  require_lowercase: boolean;
  require_numbers: boolean;
  require_special_chars: boolean;
};

export type UserConfigType = {
  enable_global_session_timeout: boolean;
  global_session_timeout_interval: string;
  restrict_access_token_to_admins: boolean;
  allow_access_token_for_external_user: boolean;
  default_ttl_for_new_tokens: string;
};
