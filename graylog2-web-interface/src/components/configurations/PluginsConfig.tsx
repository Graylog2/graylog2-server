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
import { useMemo } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Navigate, Routes, Route, useResolvedPath } from 'react-router-dom';
import URI from 'urijs';

import { SystemClusterConfig } from '@graylog/server-api';

import ConfigletContainer from 'pages/configurations/ConfigletContainer';
import usePluginEntities from 'hooks/usePluginEntities';
import { CLUSTER_CONFIG_QUERY_KEY } from 'hooks/useClusterConfig';
import UserNotification from 'util/UserNotification';
import { Col, NavItem } from 'components/bootstrap';
import Spinner from 'components/common/Spinner';
import { FetchErrorAlert, LinkContainer } from 'components/common';
import useLocation from 'routing/useLocation';
import usePermissions from 'hooks/usePermissions';
import { SectionNav, SectionNavItem } from 'components/configurations/SectionNav';
import type { SystemConfiguration } from 'views/types';

type PluginSectionLinkProps = {
  configType: string;
  displayName: string;
};

const PluginSectionLink = ({ configType, displayName }: PluginSectionLinkProps) => {
  const absolutePath = useResolvedPath(configType);
  const location = useLocation();

  const isActive =
    URI(location.pathname).equals(absolutePath.pathname) || location.pathname.startsWith(absolutePath.pathname);

  return (
    <SectionNavItem className={isActive ? 'active' : undefined}>
      <LinkContainer key={`plugin-nav-${configType}`} to={configType}>
        <NavItem title={displayName} withMinHeight={false}>
          {displayName}
        </NavItem>
      </LinkContainer>
    </SectionNavItem>
  );
};

type PluginConfigSectionProps = {
  systemConfig: SystemConfiguration;
  updateConfig: (config: unknown) => Promise<unknown>;
};

const PluginConfigSection = ({
  systemConfig: { configType, skipClusterConfigRequest, component: SystemConfigComponent },
  updateConfig,
}: PluginConfigSectionProps) => {
  const { data, error, isLoading } = useQuery({
    queryKey: [...CLUSTER_CONFIG_QUERY_KEY, configType],
    queryFn: () => SystemClusterConfig.read(configType),
    enabled: !skipClusterConfigRequest,
  });

  if (isLoading) {
    return <Spinner />;
  }

  if (error && !data) {
    return <FetchErrorAlert message="Could not load configuration" error={error} />;
  }

  return <SystemConfigComponent config={data ?? undefined} updateConfig={updateConfig} />;
};

const useUpdatePluginConfig = () => {
  const queryClient = useQueryClient();
  const { mutateAsync } = useMutation({
    mutationFn: ({ configType, config }: { configType: string; config: unknown }) =>
      SystemClusterConfig.update(configType, config),
    onSuccess: (_response, { configType }) => {
      UserNotification.success('Configuration updated successfully');

      return queryClient.invalidateQueries({ queryKey: [...CLUSTER_CONFIG_QUERY_KEY, configType] });
    },
    onError: (error, { configType }) =>
      UserNotification.error(`Configuration update failed: ${error}`, `Could not update configuration: ${configType}`),
  });

  return (configType: string) => (config: unknown) => mutateAsync({ configType, config });
};

const PluginsConfig = () => {
  const { isPermitted } = usePermissions();
  const originalPluginSystemConfigs = usePluginEntities('systemConfigurations');
  const pluginSystemConfigs = useMemo(
    () =>
      originalPluginSystemConfigs
        .filter((config) => typeof config?.useCondition !== 'function' || config.useCondition())
        .filter((config) => (config.readPermission ? isPermitted(config.readPermission) : true)), // defaults to true for backwards compatibility. should be removed once all plugins have a permission added
    [originalPluginSystemConfigs, isPermitted],
  );
  const onUpdate = useUpdatePluginConfig();

  if (!pluginSystemConfigs) {
    return <Spinner />;
  }

  return (
    <>
      <Col md={2}>
        <SectionNav>
          {pluginSystemConfigs.map(({ displayName, configType }) => {
            const name = displayName || configType;

            return <PluginSectionLink key={configType} configType={configType} displayName={name} />;
          })}
        </SectionNav>
      </Col>
      <Col md={8} lg={5}>
        <Routes>
          <Route path="/" element={<Navigate to={pluginSystemConfigs[0].configType} replace />} />
          {pluginSystemConfigs.map((systemConfig) => (
            <Route
              path={systemConfig.configType}
              key={systemConfig.configType}
              element={
                <ConfigletContainer title={systemConfig.configType} key={`plugin-section-${systemConfig.configType}`}>
                  <PluginConfigSection
                    key={`system-configuration-${systemConfig.configType}`}
                    systemConfig={systemConfig}
                    updateConfig={onUpdate(systemConfig.configType)}
                  />
                </ConfigletContainer>
              }
            />
          ))}
        </Routes>
      </Col>
    </>
  );
};

export default PluginsConfig;
