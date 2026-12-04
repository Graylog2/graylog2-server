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
import { useMutation, useQueryClient } from '@tanstack/react-query';

import ApiRoutes from 'routing/ApiRoutes';
import { qualifyUrl } from 'util/URLUtils';
import UserNotification from 'util/UserNotification';
import fetch from 'logic/rest/FetchProvider';

export type SaveStreamPipelinesConnectionProps = {
  connectPipelineIds: Array<string>;
  disconnectPipelineIds: Array<string>;
  streamId: string;
};

const saveStreamPipelinesConnection = async ({
  connectPipelineIds,
  disconnectPipelineIds,
  streamId,
}: SaveStreamPipelinesConnectionProps) => {
  if (connectPipelineIds.length > 0) {
    await fetch('POST', qualifyUrl(ApiRoutes.ConnectionsController.to_stream_connect().url), {
      pipeline_ids: connectPipelineIds,
      stream_id: streamId,
    });
  }

  if (disconnectPipelineIds.length > 0) {
    await fetch('POST', qualifyUrl(ApiRoutes.ConnectionsController.to_stream_disconnect().url), {
      pipeline_ids: disconnectPipelineIds,
      stream_id: streamId,
    });
  }
};

const useStreamPipelinesConnectionMutation = (): {
  onSaveStreamPipelinesConnection: (steamPipelinesConnectionProps: SaveStreamPipelinesConnectionProps) => Promise<void>;
} => {
  const queryClient = useQueryClient();

  const { mutateAsync: onSaveStreamPipelinesConnection } = useMutation({
    mutationFn: saveStreamPipelinesConnection,

    onSuccess: () => {
      queryClient.invalidateQueries({
        queryKey: ['stream', 'pipelines', 'connections'],
      });

      UserNotification.success(
        'Saving stream pipelines connection was successful.',
        'Saving stream pipeline connection.',
      );
    },

    onError: (errorThrown) => {
      UserNotification.error(
        `Saving stream pipelines connection failed with status: ${errorThrown}`,
        'Saving stream pipeline connection.',
      );
    },
  });

  return { onSaveStreamPipelinesConnection };
};

export default useStreamPipelinesConnectionMutation;
