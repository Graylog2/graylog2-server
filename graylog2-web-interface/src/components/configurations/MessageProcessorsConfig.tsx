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

import useClusterConfig from 'hooks/useClusterConfig';
import useMessageProcessorsConfig from 'components/configurations/message-processors/useMessageProcessorsConfig';
import { ConfigurationType } from 'components/configurations/ConfigurationTypes';
import { Button, Table } from 'components/bootstrap';
import { FetchErrorAlert, IfPermitted, Spinner } from 'components/common';
import type { FormConfig, Processor, ProcessorConfig } from 'components/configurations/message-processors/Types';
import GlobalProcessingView from 'components/configurations/message-processors/GlobalProcessingView';

import ProcessingConfigModalForm from './message-processors/ProcessingConfigModalForm';

const MessageProcessorsConfig = () => {
  const [showConfigModal, setShowConfigModal] = useState<boolean>(false);
  const {
    data: processorConfig,
    error: processorConfigError,
    isLoading: isLoadingProcessorConfig,
  } = useMessageProcessorsConfig();
  const {
    data: globalConfig,
    error: globalConfigError,
    isLoading: isLoadingGlobalConfig,
  } = useClusterConfig(ConfigurationType.GLOBAL_PROCESSING_RULE_CONFIG);
  const loadError = (!processorConfig && processorConfigError) || (!globalConfig && globalConfigError);
  const viewConfig: FormConfig | undefined =
    isLoadingProcessorConfig || isLoadingGlobalConfig || loadError || !processorConfig
      ? undefined
      : { ...processorConfig, ...globalConfig, enableFutureTimestampNormalization: !!globalConfig?.grace_period };

  const openModal = () => {
    setShowConfigModal(true);
  };

  const closeModal = () => {
    setShowConfigModal(false);
  };

  const isProcessorEnabled = (processor: Processor, config: ProcessorConfig) =>
    config.disabled_processors.filter((p) => p === processor.class_name).length < 1;

  const summary = () =>
    viewConfig?.processor_order?.map((processor, idx) => {
      const status = isProcessorEnabled(processor, viewConfig) ? 'active' : 'disabled';

      return (
        <tr key={processor.name}>
          <td>{idx + 1}</td>
          <td>{processor.name}</td>
          <td>{status}</td>
        </tr>
      );
    });

  if (loadError) {
    return <FetchErrorAlert message="Could not load the Message Processors configuration" error={loadError} />;
  }

  if (!viewConfig) {
    return <Spinner />;
  }

  return (
    <div>
      <GlobalProcessingView gracePeriod={viewConfig.grace_period} />
      <h2>Message Processors Configuration</h2>
      <p>The following message processors are executed in order. Disabled processors will be skipped.</p>

      <Table bordered condensed className="top-margin">
        <thead>
          <tr>
            <th>#</th>
            <th>Processor</th>
            <th>Status</th>
          </tr>
        </thead>
        <tbody>{summary()}</tbody>
      </Table>

      <IfPermitted permissions="clusterconfigentry:edit">
        <Button bsStyle="default" bsSize="xs" onClick={openModal}>
          Edit configuration
        </Button>
      </IfPermitted>
      {showConfigModal && <ProcessingConfigModalForm closeModal={closeModal} formConfig={viewConfig} />}
    </div>
  );
};

export default MessageProcessorsConfig;
