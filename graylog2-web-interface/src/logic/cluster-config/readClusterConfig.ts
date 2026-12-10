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
import { SystemClusterConfig } from '@graylog/server-api';

import type { SearchesConfig } from 'components/search/SearchConfig';
import type { MarkdownConfigType } from 'components/common/types';
import type {
  PasswordComplexityConfigType,
  PermissionsConfigType,
  UserConfigType,
} from 'stores/configurations/ConfigurationsStore';

// Maps cluster config classes to their types. Plugins add their configs through declaration merging.
export interface ClusterConfigTypes {
  'org.graylog2.indexer.searches.SearchesClusterConfig': SearchesConfig;
  'org.graylog2.users.UserAndTeamsConfig': PermissionsConfigType;
  'org.graylog2.users.UserConfiguration': UserConfigType;
  'org.graylog2.users.PasswordComplexityConfig': PasswordComplexityConfigType;
  'org.graylog2.configuration.MarkdownConfiguration': MarkdownConfigType;
}

// The endpoint returns a different type per config class, which the generated API types can't express.
function readClusterConfig<K extends keyof ClusterConfigTypes>(configClass: K): Promise<ClusterConfigTypes[K]>;
function readClusterConfig(configClass: string): Promise<unknown> {
  return SystemClusterConfig.read(configClass);
}

export default readClusterConfig;
