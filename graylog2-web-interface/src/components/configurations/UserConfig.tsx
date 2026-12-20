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
import styled, { css } from 'styled-components';
import { Form, Formik } from 'formik';

import type { UserConfigType } from 'components/configurations/Types';
import { ConfigurationType } from 'components/configurations/ConfigurationTypes';
import useClusterConfig, { useUpdateClusterConfig } from 'hooks/useClusterConfig';
import { Button, Col, Modal, Row } from 'components/bootstrap';
import FormikInput from 'components/common/FormikInput';
import Spinner from 'components/common/Spinner';
import { FetchErrorAlert, InputDescription, ModalSubmit, IfPermitted, ISODurationInput } from 'components/common';
import useSendTelemetry from 'logic/telemetry/useSendTelemetry';
import { TELEMETRY_EVENT_TYPE } from 'logic/telemetry/Constants';

const StyledDefList = styled.dl.attrs({ className: 'deflist' })(
  ({ theme }) => css`
    &&.deflist {
      dd {
        padding-left: ${theme.spacings.md};
        margin-left: 400px;
      }
    }
  `,
);

const LabelSpan = styled.span(
  ({ theme }) => css`
    margin-left: ${theme.spacings.sm};
    font-weight: bold;
  `,
);

// Same defaults as the backend uses when no configuration was saved.
const DEFAULT_USER_CONFIG: UserConfigType = {
  enable_global_session_timeout: false,
  global_session_timeout_interval: 'PT8H',
  allow_access_token_for_external_user: false,
  restrict_access_token_to_admins: true,
  default_ttl_for_new_tokens: 'P30D',
};

// The form shows "allow users to create tokens", the inverse of restrict_access_token_to_admins.
const toFormConfig = (config: UserConfigType): UserConfigType => ({
  ...config,
  restrict_access_token_to_admins: !config.restrict_access_token_to_admins,
});

const UserConfig = () => {
  const [showModal, setShowModal] = useState<boolean>(false);
  const { data, error, isLoading } = useClusterConfig(ConfigurationType.USER_CONFIG);
  const { mutateAsync: updateConfig } = useUpdateClusterConfig(ConfigurationType.USER_CONFIG);
  const loadError = !isLoading && data === undefined ? error : null;
  const viewConfig = isLoading || loadError ? undefined : (data ?? DEFAULT_USER_CONFIG);
  const [formConfig, setFormConfig] = useState<UserConfigType | undefined>(undefined);

  const sendTelemetry = useSendTelemetry('user');

  const saveConfig = (values: UserConfigType) => {
    sendTelemetry(TELEMETRY_EVENT_TYPE.CONFIGURATIONS.USER_UPDATED, {
      app_action_value: 'configuration-save',
    });
    const newConfig = { ...values, restrict_access_token_to_admins: !values?.restrict_access_token_to_admins };

    return updateConfig(newConfig).then(
      () => setShowModal(false),
      () => {},
    );
  };

  const resetConfig = () => {
    setShowModal(false);
  };

  const timeoutIntervalValidator = (milliseconds: number) => milliseconds >= 1000;
  const defaultTokenTtlValidator = (milliseconds: number) => milliseconds >= 86400000;

  const modalTitle = 'Update User Configuration';

  return (
    <div>
      <h2>Users Configuration</h2>
      <p>These settings can be used to set a global session timeout value.</p>

      {loadError && <FetchErrorAlert message="Could not load the Users configuration" error={loadError} />}
      {!viewConfig && !loadError && <Spinner />}
      {viewConfig && (
        <>
          <StyledDefList>
            <dt>Global session timeout:</dt>
            <dd>{viewConfig.enable_global_session_timeout ? 'Enabled' : 'Disabled'}</dd>
            <dt>Timeout interval:</dt>
            <dd>{viewConfig.enable_global_session_timeout ? viewConfig.global_session_timeout_interval : '-'}</dd>
            <dt>Allow users to create personal access tokens:&nbsp;</dt>
            <dd>{!viewConfig.restrict_access_token_to_admins ? 'Enabled' : 'Disabled'}</dd>
            <dt>Allow access token for external users:&nbsp;</dt>
            <dd>{viewConfig.allow_access_token_for_external_user ? 'Enabled' : 'Disabled'}</dd>
            <dt>Default TTL for new tokens:</dt>
            <dd>{viewConfig.default_ttl_for_new_tokens ? viewConfig.default_ttl_for_new_tokens : '-'}</dd>
          </StyledDefList>

          <IfPermitted permissions="clusterconfigentry:edit">
            <p>
              <Button
                type="button"
                bsSize="xs"
                bsStyle="info"
                onClick={() => {
                  setFormConfig(toFormConfig(viewConfig));
                  setShowModal(true);
                }}>
                Edit configuration
              </Button>
            </p>
          </IfPermitted>

          <Modal isForm show={showModal && !!formConfig} onHide={resetConfig}>
            <Formik onSubmit={saveConfig} initialValues={formConfig}>
              {({ isSubmitting, values, setFieldValue }) => (
                <Form>
                  <Modal.Header>
                    <Modal.Title>{modalTitle}</Modal.Title>
                  </Modal.Header>

                  <Modal.Body>
                    <div>
                      <Row>
                        <Col sm={12}>
                          <FormikInput
                            type="checkbox"
                            name="enable_global_session_timeout"
                            id="enable_global_session_timeout"
                            label={<LabelSpan>Enable global session timeout</LabelSpan>}
                          />
                          <InputDescription help="If enabled, it will be set for all the users." />
                        </Col>
                        <Col sm={12}>
                          <fieldset>
                            <ISODurationInput
                              id="global_session_timeout_interval"
                              duration={values.global_session_timeout_interval}
                              update={(value) => setFieldValue('global_session_timeout_interval', value)}
                              label="Global session timeout interval (as ISO8601 Duration)"
                              help="Session automatically end after this amount of time, unless they are actively used. Example, for 60 seconds: PT60S, for 60 minutes: PT60M"
                              validator={timeoutIntervalValidator}
                              errorText="invalid (min: 1 second)"
                              disabled={!values.enable_global_session_timeout}
                              required
                            />
                          </fieldset>
                        </Col>
                        <Col sm={12}>
                          <FormikInput
                            type="checkbox"
                            name="restrict_access_token_to_admins"
                            id="restrict_access_token_to_admins"
                            label={<LabelSpan>Allow users to create personal access tokens</LabelSpan>}
                          />
                          <InputDescription help="If enabled, it will allow users to create access tokens." />
                        </Col>
                        <Col sm={12}>
                          <FormikInput
                            type="checkbox"
                            name="allow_access_token_for_external_user"
                            id="allow_access_token_for_external_user"
                            label={<LabelSpan>Allow access token for external users</LabelSpan>}
                          />
                          <InputDescription help="If enabled, it will allow external users to create access tokens." />
                        </Col>
                        <Col sm={12}>
                          <fieldset>
                            <ISODurationInput
                              id="default_ttl_for_new_tokens"
                              duration={values.default_ttl_for_new_tokens}
                              update={(value) => setFieldValue('default_ttl_for_new_tokens', value)}
                              label="Default TTL for new tokens (as ISO8601 Duration)"
                              help="Tokens will be automatically invalidated after this amount of time. Example, for 24 hours: PT24H, for 30 days: P30D"
                              validator={defaultTokenTtlValidator}
                              errorText="invalid (min: 1 day)"
                              disabled={!values.default_ttl_for_new_tokens}
                              required
                            />
                          </fieldset>
                        </Col>
                      </Row>
                    </div>
                  </Modal.Body>

                  <Modal.Footer>
                    <ModalSubmit
                      onCancel={resetConfig}
                      isSubmitting={isSubmitting}
                      isAsyncSubmit
                      submitLoadingText="Update configuration"
                      submitButtonText="Update configuration"
                    />
                  </Modal.Footer>
                </Form>
              )}
            </Formik>
          </Modal>
        </>
      )}
    </div>
  );
};

export default UserConfig;
