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
import { useState } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import camelCase from 'lodash/camelCase';
import upperCase from 'lodash/upperCase';

import { Button } from 'components/bootstrap';
import { Icon } from 'components/common';
import FilterRuleForm from 'components/streams/StreamDetails/output-filter/FilterRuleForm';
import type { StreamOutputFilterRule } from 'components/streams/StreamDetails/output-filter/Types';
import useStreamOutputRuleMutation from 'components/streams/hooks/useStreamOutputRuleMutation';
import useSendTelemetry from 'logic/telemetry/useSendTelemetry';
import { TELEMETRY_EVENT_TYPE } from 'logic/telemetry/Constants';

type Props = {
  filterRule: StreamOutputFilterRule;
  streamId: string;
  destinationType: string;
};

const FilterRuleEditButton = ({ streamId, filterRule, destinationType }: Props) => {
  const [showForm, setShowForm] = useState(false);
  const { updateStreamOutputRule } = useStreamOutputRuleMutation();
  const sendTelemetry = useSendTelemetry();

  const queryClient = useQueryClient();

  const onClick = () => {
    setShowForm(true);

    sendTelemetry(
      TELEMETRY_EVENT_TYPE.STREAMS[
        `STREAM_ITEM_DATA_ROUTING_${upperCase(camelCase(destinationType))}_FILTER_UPDATE_OPENED`
      ],
      {
        app_pathname: 'streams',
      },
    );
  };

  const handleSubmit = (filterOutputRule: StreamOutputFilterRule) => {
    updateStreamOutputRule({ streamId, filterOutputRule }).then(() => {
      queryClient.invalidateQueries({
        queryKey: ['streams'],
      });
      setShowForm(false);
    });
  };

  return (
    <>
      <Button bsStyle="default" bsSize="xs" onClick={onClick} title="Edit">
        <Icon size="xs" name="edit_square" />
      </Button>
      {showForm && (
        <FilterRuleForm
          title="Edit Filter Rule"
          filterRule={{ ...filterRule, destination_type: destinationType }}
          onCancel={() => setShowForm(false)}
          handleSubmit={handleSubmit}
        />
      )}
    </>
  );
};

export default FilterRuleEditButton;
