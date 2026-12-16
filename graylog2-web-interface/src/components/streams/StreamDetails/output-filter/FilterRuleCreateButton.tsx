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
  streamId: string;
  destinationType: string;
};

const newFilterRule = (streamId: string, destinationType: string): StreamOutputFilterRule => ({
  id: undefined,
  stream_id: streamId,
  destination_type: destinationType,
  title: '',
  description: '',
  status: 'enabled',
  rule: {
    operator: 'AND',
    conditions: [],
    actions: [],
  },
});

const FilterRuleCreateButton = ({ streamId, destinationType }: Props) => {
  const [showForm, setShowForm] = useState(false);
  const { createStreamOutputRule } = useStreamOutputRuleMutation();
  const sendTelemetry = useSendTelemetry();

  const queryClient = useQueryClient();

  const onClick = () => {
    setShowForm(true);

    sendTelemetry(
      TELEMETRY_EVENT_TYPE.STREAMS[
        `STREAM_ITEM_DATA_ROUTING_${upperCase(camelCase(destinationType))}_FILTER_CREATE_OPENED`
      ],
      {
        app_pathname: 'streams',
      },
    );
  };

  const handleSubmit = (filterOutputRule: StreamOutputFilterRule) => {
    createStreamOutputRule({ streamId, filterOutputRule }).then(() => {
      queryClient.invalidateQueries({
        queryKey: ['streams'],
      });
      setShowForm(false);
    });
  };

  return (
    <>
      <Button bsStyle="default" bsSize="sm" onClick={onClick} title="Create rule">
        <Icon name="add" size="sm" /> Create rule
      </Button>
      {showForm && (
        <FilterRuleForm
          title="Create Filter Rule"
          filterRule={newFilterRule(streamId, destinationType)}
          onCancel={() => setShowForm(false)}
          handleSubmit={handleSubmit}
        />
      )}
    </>
  );
};

export default FilterRuleCreateButton;
