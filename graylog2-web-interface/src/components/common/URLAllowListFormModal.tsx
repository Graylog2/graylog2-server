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
import React, { useState } from 'react';

import usePermissions from 'hooks/usePermissions';
import useUrlAllowList, { useUpdateUrlAllowList } from 'hooks/useUrlAllowList';
import { Button } from 'components/bootstrap';
import BootstrapModalForm from 'components/bootstrap/BootstrapModalForm';
import UrlAllowListForm from 'components/configurations/UrlAllowListForm';
import type { AllowListConfig } from 'components/configurations/Types';
// Explicit import to fix eslint import/no-cycle
import IfPermitted from 'components/common/IfPermitted';
import generateId from 'logic/generateId';
import useSendTelemetry from 'logic/telemetry/useSendTelemetry';
import { TELEMETRY_EVENT_TYPE } from 'logic/telemetry/Constants';

type Props = {
  newUrlEntry?: string;
  onUpdate?: () => void;
  urlType?: 'regex' | 'literal';
};

const URLAllowListFormModal = ({ newUrlEntry = '', urlType = undefined, onUpdate = () => {} }: Props) => {
  const [config, setConfig] = useState<AllowListConfig>({ entries: [], disabled: false });
  const [isValid, setIsValid] = useState<boolean>(false);
  const [newUrlEntryId, setNewUrlEntryId] = useState<string | undefined>();
  const [showConfigModal, setShowConfigModal] = useState<boolean>(false);

  const { isPermitted } = usePermissions();
  const { data: urlAllowListConfig } = useUrlAllowList({ enabled: isPermitted(['urlallowlist:read']) });
  const { updateUrlAllowList } = useUpdateUrlAllowList();
  const sendTelemetry = useSendTelemetry('urlallowlist');

  const [suggestion, setSuggestion] = useState({ newUrlEntry, urlType });

  const withNewEntry = (base: AllowListConfig, url: string, type: Props['urlType']) => {
    const id = generateId();
    setNewUrlEntryId(id);
    setConfig({
      entries: [...base.entries, { id, title: '', value: url, type: type ?? 'literal' }],
      disabled: base.disabled,
    });
  };

  // The suggested URL can still change while the modal is open, e.g. once a regex for it was generated.
  if (suggestion.newUrlEntry !== newUrlEntry || suggestion.urlType !== urlType) {
    setSuggestion({ newUrlEntry, urlType });

    if (showConfigModal) {
      withNewEntry(
        { ...config, entries: config.entries.filter((entry) => entry.id !== newUrlEntryId) },
        newUrlEntry,
        urlType,
      );
    }
  }

  const openModal = () => {
    withNewEntry(urlAllowListConfig, newUrlEntry, urlType);
    setShowConfigModal(true);
  };

  const closeModal = () => {
    setShowConfigModal(false);
  };

  const handleUpdate = (nextConfig, nextIsValid) => {
    setConfig(nextConfig);
    setIsValid(nextIsValid);
  };

  const saveConfig = (event) => {
    if (event) {
      event.preventDefault();
      event.stopPropagation();
    }

    sendTelemetry(TELEMETRY_EVENT_TYPE.URLALLOWLIST_CONFIGURATION_UPDATED, {
      app_action_value: 'configuration-update',
    });

    if (isValid) {
      updateUrlAllowList(config).then(
        () => {
          onUpdate();
          closeModal();
        },
        () => {},
      );
    }
  };

  if (urlAllowListConfig) {
    const { entries, disabled } = config;

    return (
      <>
        <IfPermitted permissions="urlallowlist:write">
          <Button bsStyle="default" bsSize="xs" onClick={openModal}>
            Add to URL allowlist
          </Button>
        </IfPermitted>
        <BootstrapModalForm
          show={showConfigModal}
          bsSize="lg"
          title="Update Allowlist Configuration"
          onCancel={closeModal}
          onSubmitForm={saveConfig}
          submitButtonDisabled={!isValid}
          submitButtonText="Update configuration">
          <h3>Allowlist URLs</h3>
          <UrlAllowListForm
            key={newUrlEntryId}
            urls={entries}
            disabled={disabled}
            onUpdate={handleUpdate}
            newEntryId={newUrlEntryId}
          />
        </BootstrapModalForm>
      </>
    );
  }

  return null;
};

export default URLAllowListFormModal;
