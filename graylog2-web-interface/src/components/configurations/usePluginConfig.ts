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

import { CLUSTER_CONFIG_QUERY_KEY } from 'hooks/useClusterConfig';
import UserNotification from 'util/UserNotification';

type PluginConfigQuery = {
  data: unknown;
  error: Error | null;
  isLoading: boolean;
};

const usePluginConfig = (configType: string, { enabled = true }: { enabled?: boolean } = {}): PluginConfigQuery => {
  const { data, error, isLoading } = useQuery({
    queryKey: [...CLUSTER_CONFIG_QUERY_KEY, configType],
    queryFn: () => SystemClusterConfig.read(configType),
    enabled,
    retry: 1,
  });

  return { data, error, isLoading };
};

export const useUpdatePluginConfig = (): ((configType: string) => (config: unknown) => Promise<unknown>) => {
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

export default usePluginConfig;
