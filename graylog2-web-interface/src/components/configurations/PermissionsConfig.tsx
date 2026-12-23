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

import type { PermissionsConfigType } from 'components/configurations/Types';
import { ConfigurationType } from 'components/configurations/ConfigurationTypes';
import useClusterConfig, { useUpdateClusterConfig } from 'hooks/useClusterConfig';
import { Button, Col, Modal, Row } from 'components/bootstrap';
import FormikInput from 'components/common/FormikInput';
import Spinner from 'components/common/Spinner';
import { FetchErrorAlert, InputDescription, ModalSubmit, IfPermitted } from 'components/common';
import useSendTelemetry from 'logic/telemetry/useSendTelemetry';
import { TELEMETRY_EVENT_TYPE } from 'logic/telemetry/Constants';

const StyledDefList = styled.dl.attrs({ className: 'deflist' })(
  ({ theme }) => css`
    &&.deflist {
      dd {
        padding-left: ${theme.spacings.md};
        margin-left: 200px;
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
const DEFAULT_PERMISSIONS_CONFIG: PermissionsConfigType = {
  allow_sharing_with_everyone: true,
  allow_sharing_with_users: true,
};

const PermissionsConfig = () => {
  const [showModal, setShowModal] = useState<boolean>(false);
  const { data, error, isLoading } = useClusterConfig(ConfigurationType.PERMISSIONS_CONFIG);
  const { mutateAsync: updateConfig } = useUpdateClusterConfig(ConfigurationType.PERMISSIONS_CONFIG);
  const loadError = !isLoading && data === undefined ? error : null;
  const config = isLoading || loadError ? undefined : (data ?? DEFAULT_PERMISSIONS_CONFIG);

  const sendTelemetry = useSendTelemetry('permissions');

  const saveConfig = (values: PermissionsConfigType) => {
    sendTelemetry(TELEMETRY_EVENT_TYPE.CONFIGURATIONS.PERMISSIONS_UPDATED, {
      app_action_value: 'configuration-save',
    });

    return updateConfig(values).then(
      () => setShowModal(false),
      () => {},
    );
  };

  const resetConfig = () => {
    setShowModal(false);
  };

  const modalTitle = 'Configure Permissions';

  return (
    <div>
      <h2>Permissions Configuration</h2>
      <p>These settings can be used to control which entity sharing options are available.</p>

      {loadError && <FetchErrorAlert message="Could not load the Permissions configuration" error={loadError} />}
      {!config && !loadError && <Spinner />}
      {config && (
        <>
          <StyledDefList>
            <dt>Share with everyone:</dt>
            <dd>{config.allow_sharing_with_everyone ? 'Enabled' : 'Disabled'}</dd>
            <dt>Share with users:</dt>
            <dd>{config.allow_sharing_with_users ? 'Enabled' : 'Disabled'}</dd>
          </StyledDefList>

          <IfPermitted permissions="clusterconfigentry:edit">
            <p>
              <Button
                type="button"
                bsSize="xs"
                bsStyle="info"
                onClick={() => {
                  setShowModal(true);
                }}>
                Edit configuration
              </Button>
            </p>
          </IfPermitted>

          <Modal isForm show={showModal} onHide={resetConfig}>
            <Formik onSubmit={saveConfig} initialValues={config}>
              {({ isSubmitting }) => (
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
                            name="allow_sharing_with_everyone"
                            id="shareWithEveryone"
                            label={<LabelSpan>Share with everyone</LabelSpan>}
                          />
                          <InputDescription help="Control whether it is possible to share with everyone." />
                        </Col>
                        <Col sm={12}>
                          <FormikInput
                            type="checkbox"
                            name="allow_sharing_with_users"
                            id="shareWithUsers"
                            label={<LabelSpan>Share with users</LabelSpan>}
                          />
                          <InputDescription help="Control whether it is possible to share with single users." />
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

export default PermissionsConfig;
