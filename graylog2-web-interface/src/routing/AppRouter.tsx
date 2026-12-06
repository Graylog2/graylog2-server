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
import React from 'react';
import { createBrowserRouter, RouterProvider } from 'react-router-dom';
import type { PluginRoute } from 'graylog-web-plugin/plugin';

import {
  AuthenticationCreatePage,
  AuthenticationBackendCreatePage,
  AuthenticationBackendDetailsPage,
  AuthenticationBackendEditPage,
  AuthenticationOverviewPage,
  AuthenticationPage,
  AuthenticatorsPage,
  AuthenticatorsEditPage,
  ConfigurationsPage,
  ContentPacksPage,
  CreateContentPackPage,
  CreateEventDefinitionPage,
  SigmaEventDefinitionPage,
  CreateEventNotificationPage,
  CreateExtractorsPage,
  DataNodeConfigurationPage,
  DataNodePage,
  DataNodeUpgradePage,
  DataNodesClusterManagementPage,
  DataNodesMigrationPage,
  DelegatedSearchPage,
  EditEventDefinitionPage,
  EditEventNotificationPage,
  EditContentPackPage,
  EditExtractorsPage,
  EnterprisePage,
  EventDefinitionsPage,
  EventNotificationsPage,
  EventsPage,
  ExportExtractorsPage,
  ExtractorsPage,
  WelcomePage,
  GrokPatternsPage,
  ImportExtractorsPage,
  IndexerFailuresPage,
  IndexSetConfigurationPage,
  IndexSetCreationPage,
  IndexSetPage,
  IndexSetFieldTypeProfileEditPage,
  IndexSetFieldTypeProfileCreatePage,
  IndexSetFieldTypeProfilesPage,
  IndexSetTemplatePage,
  IndexSetTemplatesPage,
  IndexSetTemplateCreatePage,
  IndexSetTemplateEditPage,
  IndicesPage,
  InputsPage,
  InputDiagnosisPage,
  KeyboardShortcutsPage,
  LoggersPage,
  LUTCacheDetailsPage,
  LUTCachesPage,
  LUTCachesFormPage,
  LUTDataAdaptersPage,
  LUTDataAdaptersFormPage,
  LUTDataAdapterDetailsPage,
  LUTTablesPage,
  LUTFormPage,
  LUTDetailsPage,
  NodeInputsPage,
  NotFoundPage,
  ApiBrowserPage,
  PipelineDetailsPage,
  PipelinesOverviewPage,
  ProcessBufferDumpPage,
  RoleDetailsPage,
  RoleEditPage,
  RolesOverviewPage,
  RuleDetailsPage,
  RulesPage,
  ShowContentPackPage,
  ShowEventNotificationPage,
  ShowMessagePage,
  ShowMetricsPage,
  ShowNodePage,
  SidecarAdministrationPage,
  SidecarConfigurationPage,
  SidecarEditCollectorPage,
  SidecarEditConfigurationPage,
  SidecarNewCollectorPage,
  SidecarNewConfigurationPage,
  SidecarsPage,
  SidecarStatusPage,
  CollectorsOverviewPage,
  CollectorsFleetsPage,
  CollectorsFleetDetailPage,
  CollectorsInstancesPage,
  CollectorsOnboardingInstancePage,
  CollectorsDeploymentPage,
  CollectorsSettingsPage,
  SimulatorPage,
  StartPage,
  StreamEditPage,
  StreamOutputsPage,
  StreamsPage,
  StreamDetailsPage,
  SystemNotificationsPage,
  SystemOutputsPage,
  SystemOverviewPage,
  ThreadDumpPage,
  SystemLogsPage,
  UserDetailsPage,
  UserCreatePage,
  UserEditPage,
  UserTokensEditPage,
  UsersOverviewPage,
  ViewEventDefinitionPage,
  SidecarFailureTrackingPage,
  IndexSetFieldTypesPage,
  ClusterConfigurationPage,
  ClusterCertificateManagementPage,
} from 'pages';
import AppConfig from 'util/AppConfig';
import { appPrefixed } from 'util/URLUtils';
import App from 'routing/App';
import PageContentLayout from 'components/layout/PageContentLayout';
import RoutePaths from 'routing/Routes';
import RouterErrorBoundary from 'components/errors/RouterErrorBoundary';
import RoutePermissionGuard from 'routing/RoutePermissionGuard';
import usePluginEntities from 'hooks/usePluginEntities';
import GlobalContextProviders from 'contexts/GlobalContextProviders';
import TokenManagementPage from 'pages/TokenManagementPage';
import McpOAuthConsentPage from 'pages/McpOAuthConsentPage';
import { withLUTModalProvider } from 'components/lookup-tables/contexts/ModalContext';

const renderPluginRoute = (
  { path, component: Component, parentComponent, permissions, requiredFeatureFlag }: PluginRoute,
  { insidePageLayout = false }: { insidePageLayout?: boolean } = {},
) => {
  if (requiredFeatureFlag && !AppConfig.isFeatureEnabled(requiredFeatureFlag)) {
    return null;
  }

  const ParentComponent = parentComponent ?? React.Fragment;
  const WrappedComponent = () => (
    <RoutePermissionGuard permissions={permissions} displayPageLayout={!insidePageLayout}>
      <ParentComponent>
        <Component />
      </ParentComponent>
    </RoutePermissionGuard>
  );

  return {
    path: appPrefixed(path),
    element: <WrappedComponent />,
  };
};

const routeHasAppParent = (route: PluginRoute) => route.parentComponent === App;

const AppRouter = () => {
  const pluginRoutes = usePluginEntities('routes');
  const pluginRoutesWithNullParent = pluginRoutes
    .filter((route) => route.parentComponent === null)
    .map((route) => renderPluginRoute({ ...route, parentComponent: GlobalContextProviders }));
  const pluginRoutesWithAppParent = pluginRoutes
    .filter((route) => routeHasAppParent(route))
    .map((route) => renderPluginRoute({ ...route, parentComponent: null }));
  const pluginRoutesWithParent = pluginRoutes
    .filter((route) => route.parentComponent && !routeHasAppParent(route))
    .map((route) => renderPluginRoute(route));
  const standardPluginRoutes = pluginRoutes
    .filter((route) => route.parentComponent === undefined)
    .map((route) => renderPluginRoute(route, { insidePageLayout: true }));

  const isCloud = AppConfig.isCloud();

  let enableInputsRoute = true;

  if (AppConfig.isCloud()) {
    enableInputsRoute = AppConfig.isFeatureEnabled('cloud_inputs');
  }

  const enableDataNodeMigration = AppConfig.isFeatureEnabled('data_node_migration');

  const router = createBrowserRouter([
    ...pluginRoutesWithNullParent,

    {
      path: RoutePaths.MCP_OAUTH_CONSENT,
      element: (
        <GlobalContextProviders>
          <McpOAuthConsentPage />
        </GlobalContextProviders>
      ),
    },

    {
      path: RoutePaths.STARTPAGE,
      element: (
        <GlobalContextProviders>
          <App />
        </GlobalContextProviders>
      ),
      children: [
        { path: RoutePaths.STARTPAGE, element: <StartPage /> },
        { path: RoutePaths.SEARCH, element: <DelegatedSearchPage /> },
        ...pluginRoutesWithParent,
        ...pluginRoutesWithAppParent,
        {
          path: `${AppConfig.gl2AppPathPrefix()}/`,
          element: <PageContentLayout />,
          children: [
            { path: RoutePaths.message_show(':index', ':messageId'), element: <ShowMessagePage /> },
            { path: RoutePaths.WELCOME, element: <WelcomePage /> },
            { path: RoutePaths.API_BROWSER, element: <ApiBrowserPage /> },
            { path: RoutePaths.STREAMS, element: <StreamsPage /> },
            { path: RoutePaths.STREAM_NEW, element: <StreamsPage /> },
            { path: RoutePaths.stream_view(':streamId'), element: <StreamDetailsPage /> },
            { path: RoutePaths.stream_edit(':streamId'), element: <StreamEditPage /> },
            !isCloud && { path: RoutePaths.stream_outputs(':streamId'), element: <StreamOutputsPage /> },

            { path: RoutePaths.ALERTS.LIST, element: <EventsPage /> },
            { path: RoutePaths.ALERTS.DEFINITIONS.LIST, element: <EventDefinitionsPage /> },
            { path: RoutePaths.ALERTS.DEFINITIONS.CREATE, element: <CreateEventDefinitionPage /> },
            { path: RoutePaths.ALERTS.DEFINITIONS.SIGMA.GIT_IMPORT, element: <SigmaEventDefinitionPage /> },
            { path: RoutePaths.ALERTS.DEFINITIONS.SIGMA.FILE_IMPORT, element: <SigmaEventDefinitionPage /> },
            {
              path: RoutePaths.ALERTS.DEFINITIONS.edit(':definitionId'),
              element: <EditEventDefinitionPage />,
            },
            {
              path: RoutePaths.ALERTS.DEFINITIONS.show(':definitionId'),
              element: <ViewEventDefinitionPage />,
            },
            { path: RoutePaths.ALERTS.NOTIFICATIONS.LIST, element: <EventNotificationsPage /> },
            { path: RoutePaths.ALERTS.NOTIFICATIONS.CREATE, element: <CreateEventNotificationPage /> },
            {
              path: RoutePaths.ALERTS.NOTIFICATIONS.edit(':notificationId'),
              element: <EditEventNotificationPage />,
            },
            {
              path: RoutePaths.ALERTS.NOTIFICATIONS.show(':notificationId'),
              element: <ShowEventNotificationPage />,
            },

            enableInputsRoute && { path: RoutePaths.SYSTEM.INPUTS, element: <InputsPage /> },
            { path: RoutePaths.SYSTEM.INPUT_DIAGNOSIS(':inputId'), element: <InputDiagnosisPage /> },
            !isCloud && { path: RoutePaths.node_inputs(':nodeId'), element: <NodeInputsPage /> },
            !isCloud && { path: RoutePaths.global_input_extractors(':inputId'), element: <ExtractorsPage /> },
            !isCloud && { path: RoutePaths.local_input_extractors(':nodeId', ':inputId'), element: <ExtractorsPage /> },
            !isCloud && { path: RoutePaths.new_extractor(':nodeId', ':inputId'), element: <CreateExtractorsPage /> },
            !isCloud && {
              path: RoutePaths.edit_extractor(':nodeId', ':inputId', ':extractorId'),
              element: <EditExtractorsPage />,
            },
            !isCloud && {
              path: RoutePaths.import_extractors(':nodeId', ':inputId'),
              element: <ImportExtractorsPage />,
            },
            !isCloud && {
              path: RoutePaths.export_extractors(':nodeId', ':inputId'),
              element: <ExportExtractorsPage />,
            },

            { path: `${RoutePaths.SYSTEM.CONFIGURATIONS}/*`, element: <ConfigurationsPage /> },

            { path: RoutePaths.SYSTEM.CONTENTPACKS.LIST, element: <ContentPacksPage /> },
            { path: RoutePaths.SYSTEM.CONTENTPACKS.CREATE, element: <CreateContentPackPage /> },
            {
              path: RoutePaths.SYSTEM.CONTENTPACKS.edit(':contentPackId', ':contentPackRev'),
              element: <EditContentPackPage />,
            },
            { path: RoutePaths.SYSTEM.CONTENTPACKS.show(':contentPackId'), element: <ShowContentPackPage /> },

            { path: RoutePaths.SYSTEM.GROKPATTERNS, element: <GrokPatternsPage /> },

            { path: RoutePaths.SYSTEM.INDEX_SETS.CREATE, element: <IndexSetCreationPage /> },
            { path: RoutePaths.SYSTEM.INDEX_SETS.SHOW(':indexSetId'), element: <IndexSetPage /> },
            { path: RoutePaths.SYSTEM.INDEX_SETS.CONFIGURATION(':indexSetId'), element: <IndexSetConfigurationPage /> },
            { path: RoutePaths.SYSTEM.INDEX_SETS.FIELD_TYPES(':indexSetId'), element: <IndexSetFieldTypesPage /> },

            { path: RoutePaths.SYSTEM.INDICES.LIST, element: <IndicesPage /> },
            !isCloud && { path: RoutePaths.SYSTEM.INDICES.FAILURES, element: <IndexerFailuresPage /> },

            { path: RoutePaths.SYSTEM.LOOKUPTABLES.OVERVIEW, element: withLUTModalProvider(LUTTablesPage) },
            { path: RoutePaths.SYSTEM.LOOKUPTABLES.show(':lutIdOrName'), element: <LUTDetailsPage /> },
            { path: RoutePaths.SYSTEM.LOOKUPTABLES.CREATE, element: <LUTFormPage /> },
            { path: RoutePaths.SYSTEM.LOOKUPTABLES.edit(':lutIdOrName'), element: <LUTFormPage /> },

            { path: RoutePaths.SYSTEM.LOOKUPTABLES.CACHES.OVERVIEW, element: withLUTModalProvider(LUTCachesPage) },
            { path: RoutePaths.SYSTEM.LOOKUPTABLES.CACHES.show(':cacheIdOrName'), element: <LUTCacheDetailsPage /> },
            { path: RoutePaths.SYSTEM.LOOKUPTABLES.CACHES.CREATE, element: <LUTCachesFormPage /> },
            { path: RoutePaths.SYSTEM.LOOKUPTABLES.CACHES.edit(':cacheIdOrName'), element: <LUTCachesFormPage /> },
            {
              path: RoutePaths.SYSTEM.LOOKUPTABLES.DATA_ADAPTERS.OVERVIEW,
              element: withLUTModalProvider(LUTDataAdaptersPage),
            },
            { path: RoutePaths.SYSTEM.LOOKUPTABLES.DATA_ADAPTERS.CREATE, element: <LUTDataAdaptersFormPage /> },
            {
              path: RoutePaths.SYSTEM.LOOKUPTABLES.DATA_ADAPTERS.edit(':adapterIdOrName'),
              element: <LUTDataAdaptersFormPage />,
            },
            {
              path: RoutePaths.SYSTEM.LOOKUPTABLES.DATA_ADAPTERS.show(':adapterIdOrName'),
              element: <LUTDataAdapterDetailsPage />,
            },

            { path: RoutePaths.SYSTEM.PIPELINES.OVERVIEW, element: <PipelinesOverviewPage /> },
            { path: RoutePaths.SYSTEM.PIPELINES.RULES, element: <RulesPage /> },
            { path: RoutePaths.SYSTEM.PIPELINES.RULE(':ruleId'), element: <RuleDetailsPage /> },
            { path: RoutePaths.SYSTEM.PIPELINES.SIMULATOR, element: <SimulatorPage /> },
            { path: RoutePaths.SYSTEM.PIPELINES.PIPELINE(':pipelineId'), element: <PipelineDetailsPage /> },

            !isCloud && { path: RoutePaths.SYSTEM.CLUSTER.NODES, element: <ClusterConfigurationPage /> },
            !isCloud && {
              path: `${RoutePaths.SYSTEM.CLUSTER.DATANODE_CONFIGURATION}/*`,
              element: <DataNodeConfigurationPage />,
            },
            !isCloud && {
              path: RoutePaths.SYSTEM.CLUSTER.DATANODE_DASHBOARD,
              element: <DataNodesClusterManagementPage />,
            },
            !isCloud && {
              path: RoutePaths.SYSTEM.CLUSTER.CERTIFICATE_MANAGEMENT,
              element: <ClusterCertificateManagementPage />,
            },
            !isCloud && { path: RoutePaths.SYSTEM.CLUSTER.DATANODE_UPGRADE, element: <DataNodeUpgradePage /> },
            !isCloud &&
              enableDataNodeMigration && {
                path: RoutePaths.SYSTEM.CLUSTER.DATANODE_MIGRATION,
                element: <DataNodesMigrationPage />,
              },

            !isCloud && { path: RoutePaths.SYSTEM.CLUSTER.NODE_SHOW(':nodeId'), element: <ShowNodePage /> },
            !isCloud && {
              path: `${RoutePaths.SYSTEM.CLUSTER.DATANODE_SHOW(':dataNodeId')}/*`,
              element: <DataNodePage />,
            },

            !isCloud && { path: RoutePaths.SYSTEM.LOGGING, element: <LoggersPage /> },
            { path: RoutePaths.SYSTEM.METRICS(':nodeId'), element: <ShowMetricsPage /> },

            !isCloud && { path: RoutePaths.SYSTEM.OUTPUTS, element: <SystemOutputsPage /> },

            !isCloud && { path: RoutePaths.SYSTEM.AUTHENTICATION.BACKENDS.ACTIVE, element: <AuthenticationPage /> },
            !isCloud && {
              path: RoutePaths.SYSTEM.AUTHENTICATION.BACKENDS.CREATE,
              element: <AuthenticationCreatePage />,
            },
            !isCloud && {
              path: RoutePaths.SYSTEM.AUTHENTICATION.BACKENDS.OVERVIEW,
              element: <AuthenticationOverviewPage />,
            },
            !isCloud && {
              path: RoutePaths.SYSTEM.AUTHENTICATION.BACKENDS.show(':backendId'),
              element: <AuthenticationBackendDetailsPage />,
            },
            !isCloud && {
              path: RoutePaths.SYSTEM.AUTHENTICATION.BACKENDS.edit(':backendId'),
              element: <AuthenticationBackendEditPage />,
            },
            !isCloud && {
              path: RoutePaths.SYSTEM.AUTHENTICATION.BACKENDS.createBackend(':name'),
              element: <AuthenticationBackendCreatePage />,
            },

            !isCloud && { path: RoutePaths.SYSTEM.AUTHENTICATION.AUTHENTICATORS.SHOW, element: <AuthenticatorsPage /> },
            !isCloud && {
              path: RoutePaths.SYSTEM.AUTHENTICATION.AUTHENTICATORS.EDIT,
              element: <AuthenticatorsEditPage />,
            },

            { path: RoutePaths.SYSTEM.USERS.OVERVIEW, element: <UsersOverviewPage /> },
            { path: RoutePaths.SYSTEM.USERS.CREATE, element: <UserCreatePage /> },
            { path: RoutePaths.SYSTEM.USERS.show(':userId'), element: <UserDetailsPage /> },
            { path: RoutePaths.SYSTEM.USERS.edit(':userId'), element: <UserEditPage /> },
            { path: RoutePaths.SYSTEM.USERS.TOKENS.edit(':userId'), element: <UserTokensEditPage /> },
            { path: RoutePaths.SYSTEM.USERS_TOKEN_MANAGEMENT.overview, element: <TokenManagementPage /> },

            { path: RoutePaths.SYSTEM.AUTHZROLES.OVERVIEW, element: <RolesOverviewPage /> },
            { path: RoutePaths.SYSTEM.AUTHZROLES.show(':roleId'), element: <RoleDetailsPage /> },
            { path: RoutePaths.SYSTEM.AUTHZROLES.edit(':roleId'), element: <RoleEditPage /> },

            { path: RoutePaths.SYSTEM.OVERVIEW, element: <SystemOverviewPage /> },
            { path: RoutePaths.SYSTEM.NOTIFICATIONS, element: <SystemNotificationsPage /> },
            { path: RoutePaths.SYSTEM.PROCESSBUFFERDUMP(':nodeId'), element: <ProcessBufferDumpPage /> },
            { path: RoutePaths.SYSTEM.THREADDUMP(':nodeId'), element: <ThreadDumpPage /> },
            { path: RoutePaths.SYSTEM.SYSTEMLOGS(':nodeId'), element: <SystemLogsPage /> },
            { path: RoutePaths.SYSTEM.ENTERPRISE, element: <EnterprisePage /> },

            { path: RoutePaths.SYSTEM.SIDECARS.OVERVIEW, element: <SidecarsPage /> },
            { path: RoutePaths.SYSTEM.SIDECARS.STATUS(':sidecarId'), element: <SidecarStatusPage /> },
            { path: RoutePaths.SYSTEM.SIDECARS.ADMINISTRATION, element: <SidecarAdministrationPage /> },
            { path: RoutePaths.SYSTEM.SIDECARS.CONFIGURATION, element: <SidecarConfigurationPage /> },
            { path: RoutePaths.SYSTEM.SIDECARS.FAILURE_TRACKING, element: <SidecarFailureTrackingPage /> },
            { path: RoutePaths.SYSTEM.SIDECARS.NEW_CONFIGURATION, element: <SidecarNewConfigurationPage /> },
            {
              path: RoutePaths.SYSTEM.SIDECARS.EDIT_CONFIGURATION(':configurationId'),
              element: <SidecarEditConfigurationPage />,
            },
            { path: RoutePaths.SYSTEM.SIDECARS.NEW_COLLECTOR, element: <SidecarNewCollectorPage /> },
            { path: RoutePaths.SYSTEM.SIDECARS.EDIT_COLLECTOR(':collectorId'), element: <SidecarEditCollectorPage /> },

            { path: RoutePaths.SYSTEM.COLLECTORS.OVERVIEW, element: <CollectorsOverviewPage /> },
            { path: RoutePaths.SYSTEM.COLLECTORS.FLEETS, element: <CollectorsFleetsPage /> },
            { path: `${RoutePaths.SYSTEM.COLLECTORS.FLEETS}/new`, element: <CollectorsFleetsPage /> },
            { path: `${RoutePaths.SYSTEM.COLLECTORS.FLEETS}/:fleetId`, element: <CollectorsFleetDetailPage /> },
            { path: RoutePaths.SYSTEM.COLLECTORS.INSTANCES, element: <CollectorsInstancesPage /> },
            {
              path: RoutePaths.SYSTEM.COLLECTORS.ONBOARDING_INSTANCE(':instanceUid'),
              element: <CollectorsOnboardingInstancePage />,
            },
            { path: RoutePaths.SYSTEM.COLLECTORS.DEPLOYMENT, element: <CollectorsDeploymentPage /> },
            { path: RoutePaths.SYSTEM.COLLECTORS.SETTINGS, element: <CollectorsSettingsPage /> },

            { path: RoutePaths.KEYBOARD_SHORTCUTS, element: <KeyboardShortcutsPage /> },
            {
              path: RoutePaths.SYSTEM.INDICES.FIELD_TYPE_PROFILES.OVERVIEW,
              element: <IndexSetFieldTypeProfilesPage />,
            },
            {
              path: RoutePaths.SYSTEM.INDICES.FIELD_TYPE_PROFILES.edit(':profileId'),
              element: <IndexSetFieldTypeProfileEditPage />,
            },
            {
              path: RoutePaths.SYSTEM.INDICES.FIELD_TYPE_PROFILES.CREATE,
              element: <IndexSetFieldTypeProfileCreatePage />,
            },
            !isCloud && {
              path: RoutePaths.SYSTEM.INDICES.TEMPLATES.view(':templateId'),
              element: <IndexSetTemplatePage />,
            },
            !isCloud && { path: RoutePaths.SYSTEM.INDICES.TEMPLATES.OVERVIEW, element: <IndexSetTemplatesPage /> },
            !isCloud && { path: RoutePaths.SYSTEM.INDICES.TEMPLATES.CREATE, element: <IndexSetTemplateCreatePage /> },
            !isCloud && {
              path: RoutePaths.SYSTEM.INDICES.TEMPLATES.edit(':templateId'),
              element: <IndexSetTemplateEditPage />,
            },
            ...standardPluginRoutes,
            { path: '*', element: <NotFoundPage displayPageLayout={false} /> },
          ].filter((route) => !!route),
        },
        { path: RoutePaths.NOTFOUND, element: <NotFoundPage /> },
      ],
    },
  ]);

  return (
    <RouterErrorBoundary>
      <RouterProvider router={router} future={{ v7_startTransition: true }} />
    </RouterErrorBoundary>
  );
};

export default AppRouter;
