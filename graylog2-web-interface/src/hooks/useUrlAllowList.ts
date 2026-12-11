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

import { SystemUrlAllowlist } from '@graylog/server-api';

import type { AllowListConfig } from 'components/configurations/Types';
import { ConfigurationType } from 'components/configurations/ConfigurationTypes';
import { CLUSTER_CONFIG_QUERY_KEY } from 'hooks/useClusterConfig';
import UserNotification from 'util/UserNotification';

export const URL_ALLOWLIST_QUERY_KEY = ['system', 'urlallowlist'];

const useUrlAllowList = ({ enabled = true }: { enabled?: boolean } = {}): {
  data: AllowListConfig | undefined;
  error: Error | null;
} => {
  const { data, error } = useQuery({
    queryKey: URL_ALLOWLIST_QUERY_KEY,
    queryFn: () => SystemUrlAllowlist.get(),
    enabled,
  });

  return { data, error };
};

export const useUpdateUrlAllowList = (): { updateUrlAllowList: (config: AllowListConfig) => Promise<unknown> } => {
  const queryClient = useQueryClient();
  const { mutateAsync: updateUrlAllowList } = useMutation({
    mutationFn: (config: AllowListConfig) => SystemUrlAllowlist.put(config),
    onSuccess: (_result, config) => {
      UserNotification.success('Url allowlist Configuration updated successfully');
      // Other nodes may still serve their cached allowlist, so a reload could return the old one.
      queryClient.setQueryData(URL_ALLOWLIST_QUERY_KEY, config);

      return queryClient.invalidateQueries({
        queryKey: [...CLUSTER_CONFIG_QUERY_KEY, ConfigurationType.URL_ALLOWLIST_CONFIG],
      });
    },
    onError: (error) =>
      UserNotification.error(`Url allowlist config update failed: ${error}`, 'Could not update Url allowlist'),
  });

  return { updateUrlAllowList };
};

export default useUrlAllowList;
