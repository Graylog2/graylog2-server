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

import useClusterConfig, { useUpdateClusterConfig } from 'hooks/useClusterConfig';
import { ConfigurationType } from 'components/configurations/ConfigurationTypes';
import { BootstrapModalForm, Button, Input } from 'components/bootstrap';
import { FetchErrorAlert, IfPermitted } from 'components/common';
import Spinner from 'components/common/Spinner';
import 'moment-duration-format';
import { DocumentationLink } from 'components/support';
import DocsHelper from 'util/DocsHelper';

export type McpConfigType = {
  enable_remote_access: boolean;
  enable_output_schema: boolean;
  enable_input_validation: boolean;
};

const McpConfig = () => {
  const [showConfigModal, setShowConfigModal] = useState<boolean>(false);
  const [modalConfig, setModalConfig] = useState<McpConfigType | undefined>(undefined);
  const { data: viewConfig, error, isLoading } = useClusterConfig(ConfigurationType.MCP_CONFIG);
  const { mutate: updateConfig } = useUpdateClusterConfig(ConfigurationType.MCP_CONFIG);

  const openModal = () => {
    setModalConfig(viewConfig);
    setShowConfigModal(true);
  };

  const onModalClickEnableRemoteAccess = () => {
    setModalConfig({ ...modalConfig, enable_remote_access: !modalConfig.enable_remote_access });
  };

  const onModalClickEnableOutputSchema = () => {
    setModalConfig({ ...modalConfig, enable_output_schema: !modalConfig.enable_output_schema });
  };

  const onModalClickEnableInputValidation = () => {
    setModalConfig({ ...modalConfig, enable_input_validation: !modalConfig.enable_input_validation });
  };

  const onModalCancel = () => {
    setShowConfigModal(false);
  };

  const onModalSave = () => {
    updateConfig(modalConfig, { onSuccess: () => setShowConfigModal(false) });
  };

  if (!viewConfig && error && !isLoading) {
    return <FetchErrorAlert message="Could not load the MCP configuration" error={error} />;
  }

  if (!viewConfig) {
    return <Spinner />;
  }

  return (
    <div>
      <h2>MCP Server Configuration</h2>
      <br />
      <p>Activate MCP (Model Context Protocol) to enable LLM-powered communication and automation with your cluster.</p>
      <p>
        See the{' '}
        <DocumentationLink text="MCP connection documentation" page={DocsHelper.PAGES.MCP_SERVER} displayIcon={false} />{' '}
        for client setup instructions.
      </p>
      <hr />
      <dl className="deflist">
        <dt>Remote MCP access</dt>
        <dd>{viewConfig.enable_remote_access ? 'Enabled' : 'Disabled'}</dd>
        <br />
        <dt>Output schema</dt>
        <dd>{viewConfig.enable_output_schema ? 'Enabled' : 'Disabled'}</dd>
        <br />
        <dt>Input validation</dt>
        <dd>{viewConfig.enable_input_validation ? 'Enabled' : 'Disabled'}</dd>
      </dl>

      <IfPermitted permissions="clusterconfigentry:edit">
        <Button bsStyle="default" bsSize="xs" onClick={openModal}>
          Edit configuration
        </Button>
      </IfPermitted>

      {showConfigModal && modalConfig && (
        <BootstrapModalForm
          show
          bsSize="large"
          title="Update MCP Server Configuration"
          onSubmitForm={onModalSave}
          onCancel={onModalCancel}
          submitButtonText="Update configuration">
          <fieldset>
            <Input
              id="enable-remote-access-checkbox"
              type="checkbox"
              label="Enable remote MCP access"
              name="enabled"
              checked={modalConfig.enable_remote_access}
              onChange={onModalClickEnableRemoteAccess}
            />
            <Input
              id="enable-output-schema-checkbox"
              disabled={!modalConfig.enable_remote_access}
              type="checkbox"
              label="Enable Output Schema generation"
              name="output-schema-enabled"
              checked={modalConfig.enable_output_schema}
              onChange={onModalClickEnableOutputSchema}
            />
            <Input
              id="enable-input-validation-checkbox"
              disabled={!modalConfig.enable_remote_access}
              type="checkbox"
              label="Enable Tool Input Validation"
              name="input-validation-enabled"
              checked={modalConfig.enable_input_validation}
              onChange={onModalClickEnableInputValidation}
            />
          </fieldset>
        </BootstrapModalForm>
      )}
    </div>
  );
};

export default McpConfig;
