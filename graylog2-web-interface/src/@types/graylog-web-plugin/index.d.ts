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
import type * as React from 'react';

import type FetchError from 'logic/errors/FetchError';
import type { DataTieringConfig } from 'components/indices/data-tiering';
import type { IndexArchiveBinding } from 'components/indices/archive/types';
import type { Attribute } from 'stores/PaginationTypes';
import type { QualifiedUrl } from 'routing/Routes';
import type { QuickJumpQueryAction } from 'components/quick-jump/Types';
import type User from 'logic/users/User';
import type { EventDefinition } from 'components/event-definitions/event-definitions-types';
import type { Stream } from 'logic/streams/types';
import type { IndexSetEntity } from 'components/indices/IndexSetsOverview/types';
import type { ColumnRenderersByAttribute } from 'components/common/EntityDataTable/types';
import type { StepType } from 'components/common/Wizard';
import type { InputSetupWizardStep } from 'components/inputs/InputSetupWizard';
import type { TelemetryEventType } from 'logic/telemetry/TelemetryContext';
import type { RightSidebarContextType } from 'contexts/RightSidebarContext';
import type { HotkeyCollection, ScopeName } from 'contexts/HotkeysContext';

type PluginNavigationLink = {
  path: QualifiedUrl<string>;
  children?: never;
};

interface PluginNavigationItems {
  key: string;
  component: React.ComponentType;
}

// What the layout needs to know about a global sidebar.
type GlobalSidebarVisibility = 'closed' | 'expanded' | 'collapsed';

interface GlobalNotification {
  key: string;
  component: React.ComponentType;
}

interface NavigationBadge {
  key: string;
  component: React.ComponentType;
  useCondition: () => boolean;
}

interface PluginPages {
  search?: {
    component: React.ComponentType;
  };
}

interface PluginPageFooter {
  component: React.ComponentType;
}

interface ForwarderInput {
  id: string;
  title: string;
}

interface Forwarder {
  title: string;
  node_id: string;
}
interface PluginForwarder {
  ForwarderReceivedBy: React.ComponentType<{
    inputId: string;
    forwarderNodeId: string;
  }>;
  fetchForwarderInput: (inputId: string) => Promise<ForwarderInput>;
  fetchForwarderNode: (nodeId: string) => Promise<Forwarder>;
  fetchForwarderNodes?: (nodeIds: Array<string>) => Promise<Array<Forwarder>>;
  isLocalNode: (nodeId: string) => Promise<boolean>;
  messageLoaders: {
    ForwarderInputDropdown: React.ComponentType<{
      autoLoadMessage?: boolean;
      preselectedInputId?: string;
      title?: string;
      label?: string;
      loadButtonDisabled?: boolean;
      onLoadMessage: (selectedInput: string) => void;
    }>;
  };
}

interface PluginCloud {
  oktaUserForm: {
    fields: {
      username: React.ComponentType<{}> | null;
      email: React.ComponentType<{}>;
      password: React.ComponentType<{}>;
    };
    validations: {
      password: (
        errors: { [name: string]: string },
        password: string,
        passwordRepeat: string,
      ) => { [name: string]: string };
    };
    extractSubmitError: (errors: FetchError) => string;
    onCreate: (formData: { [name: string]: string }) => { [name: string]: string };
  };
}
interface InputConfiguration {
  type: string;
  component: React.ComponentType<{}>;
  embeddedComponent?: React.ComponentType<{}>;
}
interface ProviderType {
  type: string;
  title?: string;
  formComponent: React.ComponentType<{
    onErrorChange: (error?: string) => void;
    setLoginFormState: (loginFormState: string) => void;
  }>;
}

interface LogoutHook {
  (): void | Promise<unknown>;
}

type DataTiering = {
  type: string;
  TiersConfigurationFields: React.ComponentType<{
    valuesPrefix?: string;
    hiddenFields?: string[];
    immutableFields?: string[];
    ignoreFieldRestrictions?: boolean;
  }>;
  TiersSummary: React.ComponentType<{
    config: DataTieringConfig;
  }>;
  WarmTierReadinessInfo: React.ComponentType;
  DeleteFailedSnapshotMenuItem: React.ComponentType<{
    eventKey: string;
    indexSetId: string;
  }>;
  ArchiveRetentionFields?: React.ComponentType<{
    valuesPrefix?: string;
    archivingEnabled: boolean;
    hiddenFields?: string[];
    immutableFields?: string[];
    ignoreFieldRestrictions?: boolean;
  }>;
  useIndexSetSubmitConfirmation?: (options?: {
    enabled?: boolean;
  }) => (initialValues: unknown, values: unknown) => { title: string; message: string } | null;
};

type InputSetupWizard = {
  EnterpriseInputSetupWizard: React.ComponentType<{
    openSteps: { [key in InputSetupWizardStep]?: StepType };
  }>;
  InputFailureLink: React.ComponentType<{
    failureType: string;
    inputId: string;
    children: React.ReactNode;
  }>;
  ExtraSetupWizardStep: React.ComponentType;
};

type License = {
  TrafficGraph: React.ComponentType;
  TrafficGraphWithLicenseMetrics: React.ComponentType;
  EnterpriseProductLink: React.ComponentType<{
    children: React.ReactNode;
    href: string;
    clusterId: string;
    licenseSubject?: string;
  }>;
};

type CreatorTelemetryEvent = {
  type: TelemetryEventType;
  section: string;
  actionValue: string;
};

type RouteGenerator = (id: string, type: string) => QualifiedUrl<string>;

type EntityTypeRouteGenerator = { type: string; route: (id: string) => QualifiedUrl<string> };

type EntityTypeTitle = { type: string; title: string };

type IndexRetentionConfig = {
  type: string;
  displayName: string;
  configComponent: React.ComponentType<IndexRetentionConfigComponentProps>;
  summaryComponent: React.ComponentType<IndexRetentionSummaryComponentProps>;
};

type StreamsOverviewTableElement = {
  attributeName: string;
  group?: 'routing' | 'performance';
  attributes: Array<Attribute>;
  columnRenderers: ColumnRenderersByAttribute<Stream>;
  // Optional map of column id → backend metric fields. Plugins use this to plug their
  // columns into the open-source `POST /streams/metrics` request (e.g. enterprise's
  // `failure_count`). When the column is visible, the listed fields are added to the
  // metrics request automatically.
  metricFields?: Record<string, Array<string>>;
};

type IndexSetsOverviewTableElement = {
  attributeName: string;
  group?: 'configuration';
  attributes?: Array<Attribute>;
  backendAttributeIds?: Array<string>;
  columnRenderers: ColumnRenderersByAttribute<IndexSetEntity>;
};

declare module 'graylog-web-plugin/plugin' {
  type FieldValueProvider = {
    type: string;
    displayName: string;
    formComponent: React.ComponentType<{
      fieldName: string;
      config: EventDefinition['field_spec'][number];
      onChange: (nextConfig: EventDefinition['field_spec'][number]) => void;
      validation: any;
      currentUser: User;
    }>;
    summaryComponent: React.ComponentType<{
      fieldName: string;
      keys: Array<string>;
      currentUser: User;
      config: EventDefinition['field_spec'][number];
    }>;
    defaultConfig: {
      template?: string;
      table_name?: string;
      key_field?: string;
    };
    requiredFields: string[];
  };

  type Id = string;
  type Wildcard = '*';
  type Permission =
    | Wildcard
    | {
        [Entity in keyof EntityActions]:
          | `${Entity}:${Wildcard}`
          | `${Entity}:${EntityActions[Entity]}`
          | `${Entity}:${EntityActions[Entity]}:${Id}`;
      }[keyof EntityActions];
  type Permissions = Permission | Array<Permission>;

  interface EntityCreator {
    id: string;
    title: string;
    path: QualifiedUrl<string>;
    permissions?: Permissions;
    telemetryEvent?: CreatorTelemetryEvent;
    requiredFeatureFlag?: string;
    useCondition?: () => boolean;
  }

  interface EntityActions {
    alerts: 'create';
    api_browser: 'read';
    authentication: 'edit';
    buffers: 'read';
    collectors: 'create';
    // Do we need both of the following?
    clusterconfig: 'read';
    clusterconfigentry: 'read' | 'create' | 'edit' | 'delete';
    clusterconfiguration: 'read';
    clusterhealth: 'read';
    collector_fleets: 'read';
    collectors_config: 'read';
    contentpack: 'read';
    dashboards: 'create' | 'edit' | 'read';
    datanode: 'read' | 'start' | 'restart';
    decorators: 'create' | 'edit' | 'read';
    deflector: 'cycle';
    eventdefinitions: 'create' | 'delete' | 'edit' | 'read';
    eventnotifications: 'create' | 'delete' | 'edit' | 'read';
    fieldnames: 'read';
    grok_pattern: 'read';
    indexercluster: 'read';
    indexranges: 'rebuild';
    indexset_templates: 'create' | 'edit' | 'read';
    indexsets: 'create' | 'delete' | 'edit' | 'read';
    indexsets_field_restrictions: 'edit';
    indices: 'read' | 'changestate' | 'failures';
    input_types: 'create';
    inputs: 'create' | 'edit' | 'read' | 'terminate' | 'changestate';
    journal: 'read';
    jvmstats: 'read';
    lbstatus: 'change';
    licenseinfos: 'read';
    licenses: 'read';
    loggers: 'read';
    loggersmessages: 'read';
    lookuptables: 'read';
    mappingprofiles: 'read';
    mcp_server: 'access';
    metrics: 'read';
    mongodb: 'enableprofiling';
    messagecount: 'read';
    messages: 'analyze' | 'read';
    node: 'shutdown';
    notifications: 'delete' | 'read';
    outputs: 'create' | 'edit' | 'read' | 'terminate';
    pipeline: 'create' | 'delete' | 'edit' | 'read';
    pipeline_rule: 'create' | 'delete' | 'edit' | 'read';
    pipeline_connection: 'edit' | 'read';
    processbuffer: 'dump';
    processing: 'changestate';
    roles: 'delete' | 'edit' | 'read';
    searches: 'relative';
    sidecars: 'read';
    stream_outputs: 'create' | 'delete' | 'read';
    streams: 'create' | 'delete' | 'edit' | 'read' | 'changestate';
    system: 'read';
    systemjobs: 'read';
    systemmessages: 'read';
    team: 'edit';
    threads: 'dump';
    throughput: 'read';
    typemappings: 'edit';
    urlallowlist: 'read' | 'write';
    users:
      | 'create'
      | 'edit'
      | 'read'
      | 'tokenlist'
      | 'tokencreate'
      | 'tokenremove'
      | 'passwordchange'
      | 'rolesedit'
      | 'list';
    view: 'delete' | 'edit' | 'read';
  }

  interface PluginDataLake {
    StreamDataLake: React.ComponentType;
    DataLakeStatus: React.ComponentType<{
      dataLakeEnabled: boolean;
    }>;
    DataLakeJournal?: React.ComponentType<{
      nodeId: string;
    }>;
    DataLakeJobs: React.ComponentType<{
      streamId: string;
    }>;
    StreamIlluminateProcessingSection: React.ComponentType<{
      stream: Stream;
    }>;
    StreamIndexSetDataLakeWarning: React.ComponentType<{ streamId: string; isArchivingEnabled: boolean }>;
    fetchStreamDataLakeStatus: (streamId: string) => Promise<{
      id: string;
      enabled: boolean;
      stream_id: string;
      retention_time?: string;
    }>;
    fetchStreamDataLake: (streamId: string) => Promise<{
      id: string;
      archive_config_id: string;
      message_count: number;
      timestamp_from: string;
      timestamp_to: string;
      restore_history: Array<{ id: string }>;
    }>;
    DataLakeStreamDeleteWarning: React.ComponentType<{
      streamId: string;
      isEnabled: boolean;
      hasArchivedData: boolean;
      hasRetrievals: boolean;
    }>;
  }

  interface PluginArchive {
    hooks: {
      useExcludedStreams: () => Array<string>;
    };
  }

  type HelpMenuItem = {
    description: string;
    permissions?: Permission | Array<Permission>;
  } & ({ externalLink?: string } | { path?: string } | { action?: (args: { showHotkeysModal: () => void }) => void });

  interface PageNavigation {
    description: string;
    children: Array<{
      description: string;
      position?: PluginNavigation['position'];
      permissions?: Permission | Array<Permission>;
      useCondition?: () => boolean;
      requiredFeatureFlag?: string;
      path: QualifiedUrl<string>;
      exactPathMatch?: boolean;
      BadgeComponent?: React.ComponentType<{ text: string }>;
    }>;
  }

  interface PluginRoute {
    path: string;
    component: React.ComponentType;
    parentComponent?: React.ComponentType | null;
    permissions?: Permission | Array<Permission>;
    requiredFeatureFlag?: string;
  }

  interface PluginNavigationDropdownItem {
    description: string;
    path: QualifiedUrl<string>;
    end?: boolean;
    BadgeComponent?: React.ComponentType<{ text: string }>;
    position?: PluginNavigation['position'];
    permissions?: Permission | Array<Permission>;
    requiredFeatureFlag?: string;
    useCondition?: () => boolean;
  }

  type PluginNavigationDropdown = {
    children: Array<PluginNavigationDropdownItem>;
    path?: never;
  };

  type PluginNavigation = {
    description: string;
    requiredFeatureFlag?: string;
    BadgeComponent?: React.ComponentType<{ text: string }>;
    position?: { last: true; after?: never } | { after: string; last?: never } | undefined;
    permissions?: Permission | Array<Permission>;
    useCondition?: () => boolean;
  } & (PluginNavigationLink | PluginNavigationDropdown);

  type EntityLinkOnClickContext = {
    openSidebar: RightSidebarContextType['openSidebar'];
  };

  type EntityLinkTitleProps = {
    id: string;
    children: React.ReactNode;
  };

  type EntityLinkResolver = {
    uriSegment: string;
    resolve: (trailingSegments: ReadonlyArray<string>) =>
      | { grnType: string; id: string; Title?: React.ComponentType<EntityLinkTitleProps> }
      | { onClick: (context: EntityLinkOnClickContext) => void }
      // Renders the link itself, for targets only known where the link is shown, e.g. through a React context.
      | { id: string; Link: React.ComponentType<EntityLinkTitleProps> }
      | null;
  };

  interface PluginExports {
    navigation?: Array<PluginNavigation>;
    /**
     * List of nav items. Define permissions if the item should only be displayed for users with specific permissions.
     * By default, an item is active if the current URL starts with the item URL.
     * If you only want to display an item as active only when its path matches exactly, set `exactPathMatch` to true.
     */
    pageNavigation?: Array<PageNavigation>;
    dataLake?: Array<PluginDataLake>;
    archive?: Array<PluginArchive>;
    // Use this for stream-overview-only columns. Use `components.shared.entityTableElements`
    // when the extension should participate in the generic entity-table mechanism.
    'components.streams.overview.tableElements'?: Array<StreamsOverviewTableElement>;
    'components.indexSets.overview.tableElements'?: Array<IndexSetsOverviewTableElement>;
    dataTiering?: Array<DataTiering>;
    defaultNavigation?: Array<PluginNavigation>;
    navigationItems?: Array<PluginNavigationItems>;
    // Shown next to every page, after the right sidebar, e.g. the Assistant's chat. While one is open, it shares a
    // column with the right sidebar, below it.
    globalSidebars?: Array<{
      key: string;
      // `stacked` while it shares a column with the right sidebar, which then has the resize handle.
      component: React.ComponentType<{ stacked: boolean }>;
      // Called on every render of the layout, for all global sidebars in turn, so plugins must not change while the
      // page runs.
      useVisibility?: () => GlobalSidebarVisibility;
    }>;
    'navigation.badges'?: Array<NavigationBadge>;
    globalNotifications?: Array<GlobalNotification>;
    helpMenu?: Array<HelpMenuItem>;
    // Adds keyboard shortcuts to an existing scope, so `useHotkey` and the shortcut overview know them.
    hotkeys?: Array<{ scope: ScopeName; actions: HotkeyCollection['actions'] }>;
    'quickJump.queryActions'?: Array<QuickJumpQueryAction>;
    fieldValueProviders?: Array<FieldValueProvider>;
    license?: Array<License>;
    inputSetupWizard?: Array<InputSetupWizard>;
    // Global context providers allow to fetch and process data once
    // and provide the result for all components in your plugin.
    globalContextProviders?: Array<React.ComponentType<React.PropsWithChildren<{}>>>;
    // Difference between page context providers and global context providers
    // is that page context providers are rendered within the <App>.
    pageContextProviders?: Array<React.ComponentType<React.PropsWithChildren<{}>>>;
    routes?: Array<PluginRoute>;
    pages?: PluginPages;
    pageFooter?: Array<PluginPageFooter>;
    cloud?: Array<PluginCloud>;
    forwarder?: Array<PluginForwarder>;
    inputConfiguration?: Array<InputConfiguration>;
    loginProviderType?: Array<ProviderType>;
    'hooks.logout'?: Array<LogoutHook>;
    entityRoutes?: Array<RouteGenerator>;
    entityTypeRoute?: Array<EntityTypeRouteGenerator>;
    entityTypeTitles?: Array<EntityTypeTitle>;
    entityCreators?: Array<EntityCreator>;
    'users.details.segments'?: Array<{
      value: string;
      label: string;
      component: React.ComponentType<{ user: User }>;
      editPermissionRequired?: boolean;
      useCondition?: () => boolean;
    }>;
    indexRetentionConfig?: Array<IndexRetentionConfig>;
    'indices.archive'?: Array<IndexArchiveBinding>;
    inputsBadgeProviders?: Array<{
      useCondition: () => { hasIssues: boolean; title: string };
    }>;
    'markdown.entityLinkResolvers'?: Array<EntityLinkResolver>;
  }
  interface PluginMetadata {
    name?: string;
    author?: string;
    description?: string;
    license?: string;
  }
  interface PluginRegistration {
    metadata?: PluginMetadata;
    exports: PluginExports;
  }

  interface PluginManifest extends PluginRegistration {
    // eslint-disable-next-line @typescript-eslint/no-misused-new
    new (json: {}, exports: PluginExports): PluginManifest;
  }

  type WrapWithArray<T> = T extends Array<any> ? T : Array<T>;
  interface PluginStore {
    register: (manifest: PluginRegistration) => void;
    exports: <T extends keyof PluginExports>(key: T) => WrapWithArray<PluginExports[T]>;
    unregister: (manifest: PluginRegistration) => void;
    get: () => Array<PluginRegistration>;
  }

  const PluginStore: PluginStore;
  const PluginManifest: PluginManifest;
}
