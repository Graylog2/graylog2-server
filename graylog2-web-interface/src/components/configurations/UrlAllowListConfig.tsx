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

import type { AllowListConfig } from 'components/configurations/Types';
import { useUpdateUrlAllowList } from 'hooks/useUrlAllowList';
import useClusterConfig from 'hooks/useClusterConfig';
import { ConfigurationType } from 'components/configurations/ConfigurationTypes';
import { Button, Table } from 'components/bootstrap';
import { FetchErrorAlert, IfPermitted } from 'components/common';
import Spinner from 'components/common/Spinner';
import BootstrapModalForm from 'components/bootstrap/BootstrapModalForm';
import UrlAllowListForm from 'components/configurations/UrlAllowListForm';
import useSendTelemetry from 'logic/telemetry/useSendTelemetry';
import { TELEMETRY_EVENT_TYPE } from 'logic/telemetry/Constants';
import useProductName from 'brand-customization/useProductName';

// Same default as the backend uses when no allowlist was saved.
const DEFAULT_ALLOWLIST: AllowListConfig = { entries: [], disabled: true };

const UrlAllowListConfig = () => {
  const productName = useProductName();
  const [showConfigModal, setShowConfigModal] = useState(false);
  // Reads the stored config, because the allowlist endpoint may return a node's outdated cached copy.
  const { data, error, isLoading } = useClusterConfig(ConfigurationType.URL_ALLOWLIST_CONFIG);
  const loadError = !isLoading && data === undefined ? error : null;
  const viewConfig = isLoading || loadError ? undefined : (data ?? DEFAULT_ALLOWLIST);
  const { updateUrlAllowList } = useUpdateUrlAllowList();
  const [formConfig, setFormConfig] = useState<AllowListConfig | undefined>(undefined);
  const [isValid, setIsValid] = useState(false);

  const sendTelemetry = useSendTelemetry('urlallowlist');

  const summary = (): React.ReactElement<'tr'>[] => {
    const literal = 'literal';
    const { entries } = viewConfig;

    return entries.map((urlConfig, idx) => (
      <tr key={urlConfig.id}>
        <td>{idx + 1}</td>
        <td>{urlConfig.title}</td>
        <td>{urlConfig.value}</td>
        <td>{urlConfig.type === literal ? 'Exact match' : 'Regex'}</td>
      </tr>
    ));
  };

  const openModal = () => {
    setFormConfig(viewConfig);
    setShowConfigModal(true);
  };

  const closeModal = () => {
    setShowConfigModal(false);
  };

  const saveConfig = () => {
    sendTelemetry(TELEMETRY_EVENT_TYPE.CONFIGURATIONS.URL_ALLOW_LIST_UPDATED, {
      app_action_value: 'configuration-save',
    });

    if (!isValid) {
      return;
    }

    updateUrlAllowList(formConfig).then(closeModal, () => {});
  };

  const update = (newConfig: AllowListConfig, newIsValid: boolean) => {
    setFormConfig(newConfig);
    setIsValid(newIsValid);
  };

  if (loadError) {
    return <FetchErrorAlert message="Could not load the URL Allowlist configuration" error={loadError} />;
  }

  if (!viewConfig) {
    return <Spinner />;
  }

  const { disabled } = viewConfig;

  return (
    <div>
      <h2>URL Allowlist Configuration {disabled ? <small>(Disabled)</small> : <small>(Enabled)</small>}</h2>
      <p>
        When enabled, outgoing HTTP requests from {productName} servers, such as event notifications or HTTP-based data
        adapter requests, are validated against the allowlists configured here. Because the HTTP requests are made from
        the {productName} servers, they might be able to reach more sensitive systems than an external user would have
        access to, including AWS EC2 metadata, which can contain keys and other secrets, Elasticsearch and others.
        Allowlist administrative access is separate from data adapters and event notification configuration.
      </p>
      <Table bordered condensed className="top-margin">
        <thead>
          <tr>
            <th>#</th>
            <th>Title</th>
            <th>URL</th>
            <th>Type</th>
          </tr>
        </thead>
        <tbody>{summary()}</tbody>
      </Table>
      <IfPermitted permissions="urlallowlist:write">
        <Button bsStyle="default" bsSize="xs" onClick={openModal}>
          Edit configuration
        </Button>
      </IfPermitted>
      {showConfigModal && formConfig && (
        <BootstrapModalForm
          show
          bsSize="lg"
          title="Update Allowlist Configuration"
          onSubmitForm={saveConfig}
          onCancel={closeModal}
          submitButtonDisabled={!isValid}
          submitButtonText="Update configuration">
          <h3>Allowlist URLs</h3>
          <UrlAllowListForm urls={formConfig.entries} disabled={formConfig.disabled} onUpdate={update} />
        </BootstrapModalForm>
      )}
    </div>
  );
};

export default UrlAllowListConfig;
