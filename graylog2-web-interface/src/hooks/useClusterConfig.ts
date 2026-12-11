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
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

import { SystemClusterConfig } from '@graylog/server-api';

import readClusterConfig from 'logic/cluster-config/readClusterConfig';
import type { ClusterConfigTypes } from 'logic/cluster-config/readClusterConfig';
import UserNotification from 'util/UserNotification';

export const CLUSTER_CONFIG_QUERY_KEY = ['system', 'cluster_config'];

const useClusterConfig = <K extends keyof ClusterConfigTypes>(configClass: K) =>
  useQuery({
    queryKey: [...CLUSTER_CONFIG_QUERY_KEY, configClass],
    queryFn: () => readClusterConfig(configClass),
  });

export const useUpdateClusterConfig = <K extends keyof ClusterConfigTypes>(configClass: K) => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (config: ClusterConfigTypes[K]) => SystemClusterConfig.update(configClass, config),
    onSuccess: () => {
      UserNotification.success('Configuration updated successfully');
      queryClient.invalidateQueries({ queryKey: [...CLUSTER_CONFIG_QUERY_KEY, configClass] });
    },
    onError: (error) =>
      UserNotification.error(`Configuration update failed: ${error}`, `Could not update configuration: ${configClass}`),
  });
};

export default useClusterConfig;
