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
import { FetchErrorAlert, IfPermitted, InputList, ISODurationInput } from 'components/common';
import Spinner from 'components/common/Spinner';
import 'moment-duration-format';
import { DocumentationLink } from 'components/support';
import DocsHelper from 'util/DocsHelper';
import useProductName from 'brand-customization/useProductName';

export type McpConfigType = {
  enable_remote_access: boolean;
  enable_output_schema: boolean;
  enable_input_validation: boolean;
  enable_oauth: boolean;
  oauth_access_token_ttl: string;
  oauth_refresh_token_ttl: string;
  oauth_allowed_redirect_uris: Array<string>;
};

type ToggleKey = 'enable_remote_access' | 'enable_output_schema' | 'enable_input_validation' | 'enable_oauth';

// The server parses a java.time.Duration, which has no years, months or weeks
const JAVA_DURATION = /^P(?=.)(\d+D)?(T(?=.)(\d+H)?(\d+M)?(\d+(\.\d+)?S)?)?$/;
const tokenTtlValidator = (milliseconds: number, duration: string) => milliseconds > 0 && JAVA_DURATION.test(duration);

const McpConfig = () => {
  const [showConfigModal, setShowConfigModal] = useState<boolean>(false);
  const [modalConfig, setModalConfig] = useState<McpConfigType | undefined>(undefined);
  const productName = useProductName();
  const { data: viewConfig, error, isLoading } = useClusterConfig(ConfigurationType.MCP_CONFIG);
  const { mutate: updateConfig } = useUpdateClusterConfig(ConfigurationType.MCP_CONFIG);

  const openModal = () => {
    setModalConfig(viewConfig);
    setShowConfigModal(true);
  };

  const toggle = (key: ToggleKey) => () => setModalConfig({ ...modalConfig, [key]: !modalConfig[key] });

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

  const oauthDisabled = !modalConfig?.enable_remote_access || !modalConfig?.enable_oauth;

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
        <br />
        <dt>OAuth client sign-in</dt>
        <dd>{viewConfig.enable_oauth ? 'Enabled' : 'Disabled'}</dd>
        <dt>Access token lifetime</dt>
        <dd>{viewConfig.oauth_access_token_ttl}</dd>
        <dt>Refresh token lifetime</dt>
        <dd>{viewConfig.oauth_refresh_token_ttl}</dd>
        <dt>Allowed redirect URIs</dt>
        <dd>
          {viewConfig.oauth_allowed_redirect_uris?.length ? viewConfig.oauth_allowed_redirect_uris.join(', ') : '-'}
        </dd>
      </dl>

      <IfPermitted permissions="clusterconfigentry:edit">
        <Button bsStyle="info" bsSize="xs" onClick={openModal}>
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
              onChange={toggle('enable_remote_access')}
            />
            <Input
              id="enable-output-schema-checkbox"
              disabled={!modalConfig.enable_remote_access}
              type="checkbox"
              label="Enable Output Schema generation"
              name="output-schema-enabled"
              checked={modalConfig.enable_output_schema}
              onChange={toggle('enable_output_schema')}
            />
            <Input
              id="enable-input-validation-checkbox"
              disabled={!modalConfig.enable_remote_access}
              type="checkbox"
              label="Enable Tool Input Validation"
              name="input-validation-enabled"
              checked={modalConfig.enable_input_validation}
              onChange={toggle('enable_input_validation')}
            />
            <Input
              id="enable-oauth-checkbox"
              disabled={!modalConfig.enable_remote_access}
              type="checkbox"
              label="Enable OAuth client sign-in"
              name="oauth-enabled"
              help={`MCP clients only need the server URL and let users sign in through ${productName} in their browser.`}
              checked={modalConfig.enable_oauth}
              onChange={toggle('enable_oauth')}
            />
            <ISODurationInput
              id="oauth-access-token-ttl"
              label="Access token lifetime"
              help="How long an access token issued to an MCP client is valid. Clients refresh it automatically."
              duration={modalConfig.oauth_access_token_ttl}
              update={(value) => setModalConfig({ ...modalConfig, oauth_access_token_ttl: value })}
              disabled={oauthDisabled}
              validator={tokenTtlValidator}
              errorText="invalid (use days, hours, minutes or seconds)"
              required
            />
            <ISODurationInput
              id="oauth-refresh-token-ttl"
              label="Refresh token lifetime"
              help="After this period without use, the user has to authorize the client again."
              duration={modalConfig.oauth_refresh_token_ttl}
              update={(value) => setModalConfig({ ...modalConfig, oauth_refresh_token_ttl: value })}
              disabled={oauthDisabled}
              validator={tokenTtlValidator}
              errorText="invalid (use days, hours, minutes or seconds)"
              required
            />
            <InputList
              id="oauth-allowed-redirect-uris"
              name="oauth-allowed-redirect-uris"
              label="Allowed redirect URIs"
              help="Clients may use these callbacks in addition to local (loopback) and reverse domain name app callbacks (e.g. com.example.app:/callback). Use scheme: (e.g. cursor:) to allow all callbacks of an app scheme."
              values={modalConfig.oauth_allowed_redirect_uris}
              onChange={({ target: { value } }) =>
                setModalConfig({ ...modalConfig, oauth_allowed_redirect_uris: value.map(String) })
              }
              isDisabled={oauthDisabled}
            />
          </fieldset>
        </BootstrapModalForm>
      )}
    </div>
  );
};

export default McpConfig;
