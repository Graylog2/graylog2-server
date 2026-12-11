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

import { SystemMessageProcessors } from '@graylog/server-api';

import UserNotification from 'util/UserNotification';
import type { ProcessorConfig } from 'components/configurations/message-processors/Types';

const MESSAGE_PROCESSORS_CONFIG_QUERY_KEY = ['system', 'message_processors', 'config'];

const useMessageProcessorsConfig = (): {
  data: ProcessorConfig | undefined;
  error: Error | null;
  isLoading: boolean;
} => {
  const { data, error, isLoading } = useQuery({
    queryKey: MESSAGE_PROCESSORS_CONFIG_QUERY_KEY,
    queryFn: () => SystemMessageProcessors.config(),
  });

  return { data, error, isLoading };
};

export const useUpdateMessageProcessorsConfig = (): {
  updateMessageProcessorsConfig: (config: ProcessorConfig) => Promise<ProcessorConfig>;
} => {
  const queryClient = useQueryClient();
  const { mutateAsync: updateMessageProcessorsConfig } = useMutation({
    mutationFn: (config: ProcessorConfig) => SystemMessageProcessors.updateConfig(config),
    onSuccess: () => {
      UserNotification.success('Configuration updated successfully');

      return queryClient.invalidateQueries({ queryKey: MESSAGE_PROCESSORS_CONFIG_QUERY_KEY });
    },
    onError: (error) =>
      UserNotification.error(
        `Message processors config update failed: ${error}`,
        'Could not update message processors config',
      ),
  });

  return { updateMessageProcessorsConfig };
};

export default useMessageProcessorsConfig;
