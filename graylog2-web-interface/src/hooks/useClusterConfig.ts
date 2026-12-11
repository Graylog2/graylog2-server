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

type ClusterConfigQuery<T> = {
  data: T | undefined;
  error: Error | null;
  isLoading: boolean;
  isInitialLoading: boolean;
  refetch: () => Promise<unknown>;
};

const useClusterConfig = <K extends keyof ClusterConfigTypes>(
  configClass: K,
  { enabled = true }: { enabled?: boolean } = {},
): ClusterConfigQuery<ClusterConfigTypes[K]> => {
  const { data, error, isLoading, isInitialLoading, refetch } = useQuery({
    queryKey: [...CLUSTER_CONFIG_QUERY_KEY, configClass],
    queryFn: () => readClusterConfig(configClass),
    enabled,
  });

  return { data, error, isLoading, isInitialLoading, refetch };
};

type ClusterConfigMutation<T> = {
  mutate: (config: T, options?: { onSuccess?: () => void }) => void;
  mutateAsync: (config: T) => Promise<unknown>;
};

export const useUpdateClusterConfig = <K extends keyof ClusterConfigTypes>(
  configClass: K,
  { notifyOnSuccess = true }: { notifyOnSuccess?: boolean } = {},
): ClusterConfigMutation<ClusterConfigTypes[K]> => {
  const queryClient = useQueryClient();

  const { mutate, mutateAsync } = useMutation({
    mutationFn: (config: ClusterConfigTypes[K]) => SystemClusterConfig.update(configClass, config),
    onSuccess: () => {
      if (notifyOnSuccess) {
        UserNotification.success('Configuration updated successfully');
      }

      return queryClient.invalidateQueries({ queryKey: [...CLUSTER_CONFIG_QUERY_KEY, configClass] });
    },
    onError: (error) =>
      UserNotification.error(`Configuration update failed: ${error}`, `Could not update configuration: ${configClass}`),
  });

  return { mutate, mutateAsync };
};

export default useClusterConfig;
