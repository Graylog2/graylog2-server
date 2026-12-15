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
import type { MarkdownConfigType, WelcomePageConfigType } from 'components/common/types';
import type { EventsConfigType } from 'components/configurations/EventsConfig';
import type { SidecarConfigType } from 'components/configurations/SidecarConfig';
import type { McpConfigType } from 'components/configurations/McpConfig';
import type { TimestampConfig } from 'components/configurations/message-processors/Types';
import type { RenewalPolicy } from 'components/datanode/Types';
import type {
  AllowListConfig,
  PasswordComplexityConfigType,
  PermissionsConfigType,
  UserConfigType,
} from 'components/configurations/Types';

// Maps cluster config classes to their types. Plugins add their configs through declaration merging.
export interface ClusterConfigTypes {
  'org.graylog2.indexer.searches.SearchesClusterConfig': SearchesConfig;
  'org.graylog2.users.UserAndTeamsConfig': PermissionsConfigType;
  'org.graylog2.users.UserConfiguration': UserConfigType;
  'org.graylog2.users.PasswordComplexityConfig': PasswordComplexityConfigType;
  'org.graylog2.configuration.MarkdownConfiguration': MarkdownConfigType;
  'org.graylog2.configuration.WelcomePageConfiguration': WelcomePageConfigType;
  'org.graylog.events.configuration.EventsConfiguration': EventsConfigType;
  'org.graylog.plugins.sidecar.system.SidecarConfiguration': SidecarConfigType;
  'org.graylog.mcp.config.McpConfiguration': McpConfigType;
  'org.graylog2.shared.buffers.processors.TimeStampConfig': TimestampConfig;
  'org.graylog2.plugin.certificates.RenewalPolicy': RenewalPolicy;
  'org.graylog2.system.urlallowlist.UrlAllowlist': AllowListConfig;
}

// Config classes of plugins which don't add their type are `unknown`.
export type ClusterConfigType<K extends string> = K extends keyof ClusterConfigTypes ? ClusterConfigTypes[K] : unknown;

// The endpoint returns a different type per config class, which the generated API types can't express.
function readClusterConfig<K extends string>(configClass: K): Promise<ClusterConfigType<K>>;
function readClusterConfig(configClass: string): Promise<unknown> {
  return SystemClusterConfig.read(configClass);
}

export default readClusterConfig;
