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
import { PluginStore } from 'graylog-web-plugin/plugin';

import { FormSubmit, Select, Spinner, FormField } from 'components/common';
import { Alert, Button, Col, ControlLabel, FormControl, FormGroup, HelpBlock, Row } from 'components/bootstrap';
import { getValueFromInput } from 'util/FormsUtils';
import useSendTelemetry from 'logic/telemetry/useSendTelemetry';
import { TELEMETRY_EVENT_TYPE } from 'logic/telemetry/Constants';
import EntityCreateShareFormGroup from 'components/permissions/EntityCreateShareFormGroup';
import type { EntitySharePayload } from 'actions/permissions/EntityShareActions';
import type { EventNotification } from 'components/event-notifications/hooks/useEventNotifications';
import usePermissions from 'hooks/usePermissions';

import notificationTypeOptions from './notificationTypeOptions';

const getNotificationPlugin = (type: string) => {
  if (type === undefined) {
    return undefined;
  }

  return PluginStore.exports('eventNotificationTypes').find((n) => n.type === type);
};

type EventNotificationFormProps = {
  action?: 'create' | 'edit';
  notification: EventNotification;
  validation: any;
  testResult: {
    isLoading?: boolean;
    error?: boolean;
    message?: string;
  };
  formId?: string;
  embedded: boolean;
  onChange: (...args: any[]) => void;
  onCancel: (...args: any[]) => void;
  onSubmit: (...args: any[]) => void;
  onTest: (...args: any[]) => void;
};

const EventNotificationForm = ({
  action = 'edit',
  embedded,
  formId = undefined,
  notification,
  onCancel,
  validation,
  testResult,
  onSubmit,
  onChange,
  onTest,
}: EventNotificationFormProps) => {
  const sendTelemetry = useSendTelemetry();
  const [isSubmitEnabled, setIsSubmitEnabled] = useState(true);
  const { isPermitted } = usePermissions();
  const notificationTypes = PluginStore.exports('eventNotificationTypes');
  // Every condition hook runs on each render so the hook order never changes.
  const metConditions = Object.fromEntries(notificationTypes.map((type) => [type.type, type.useCondition?.() ?? true]));

  const handleSubmit = (event: React.FormEvent<HTMLFormElement>) => {
    sendTelemetry(
      action === 'create'
        ? TELEMETRY_EVENT_TYPE.NOTIFICATIONS.CREATE_CLICKED
        : TELEMETRY_EVENT_TYPE.NOTIFICATIONS.EDIT_CLICKED,
      {
        app_section: 'event-notification',
        app_action_value: `${action}-button`,
        notification_type: notification.config.type,
      },
    );

    event.preventDefault();

    onSubmit(notification);
  };

  const handleChange = (event: React.ChangeEvent<HTMLInputElement>) => {
    const { name } = event.target;

    onChange(name, getValueFromInput(event.target));
  };

  const handleConfigChange = (nextConfig: EventNotification['config']) => {
    onChange('config', nextConfig);
  };

  const handleEntityShareChange = (entityShare: EntitySharePayload) => {
    onChange('share_request', entityShare);
  };

  const handleTypeChange = (nextType: string) => {
    sendTelemetry(TELEMETRY_EVENT_TYPE.EVENTDEFINITION_NOTIFICATIONS.NOTIFICATION_TYPE_SELECTED, {
      app_section: 'event-definition-notifications',
      app_action_value: 'notification-type-select',
      notification_type: nextType,
    });

    const notificationPlugin = getNotificationPlugin(nextType);
    const defaultConfig = notificationPlugin?.defaultConfig || {};

    handleConfigChange({ ...defaultConfig, type: nextType });
  };

  const handleTestTrigger = () => {
    sendTelemetry(TELEMETRY_EVENT_TYPE.NOTIFICATIONS.EXECUTE_TEST_CLICKED, {
      app_section: 'event-notification',
      app_action_value: 'execute-test-button',
    });

    onTest(notification);
  };

  const notificationPlugin = getNotificationPlugin(notification.config.type);
  const notificationFormComponent = notificationPlugin?.formComponent
    ? React.createElement(notificationPlugin.formComponent, {
        config: notification.config,
        onChange: handleConfigChange,
        validation: validation,
        setIsSubmitEnabled: setIsSubmitEnabled,
      })
    : null;

  const isNew = action === 'create';
  const testButtonText = testResult.isLoading ? <Spinner text="Testing..." /> : 'Execute Test Notification';

  return (
    <Row>
      <Col lg={8}>
        <form onSubmit={handleSubmit} id={formId}>
          <FormField
            id="notification-title"
            name="title"
            label="Title"
            type="text"
            bsStyle={validation.errors.title ? 'error' : null}
            help={validation?.errors?.title?.[0] ?? 'Title to identify this Notification.'}
            value={notification.title}
            onChange={handleChange}
            required
            autoFocus
          />

          <FormField
            id="notification-description"
            name="description"
            label={
              <span>
                Description <small className="text-muted">(Optional)</small>
              </span>
            }
            type="textarea"
            help="Longer description for this Notification."
            value={notification.description}
            onChange={handleChange}
            rows={2}
          />

          <FormGroup controlId="notification-type" validationState={validation.errors.config ? 'error' : null}>
            <ControlLabel>Notification Type</ControlLabel>
            <Select
              id="notification-type"
              options={notificationTypeOptions(
                notificationTypes,
                isPermitted,
                action === 'edit' ? notification.config.type : undefined,
                (type) => metConditions[type.type],
              )}
              value={notification.config.type}
              onChange={handleTypeChange}
              clearable={false}
              required
            />
            <HelpBlock>{validation?.errors?.config?.[0] ?? 'Choose the type of Notification to create.'}</HelpBlock>
          </FormGroup>

          {notificationFormComponent}

          {notificationFormComponent && (
            <FormGroup>
              <ControlLabel>
                Test Notification <small className="text-muted">(Optional)</small>
              </ControlLabel>
              <FormControl.Static>
                <Button bsStyle="info" bsSize="small" disabled={testResult.isLoading} onClick={handleTestTrigger}>
                  {testButtonText}
                </Button>
              </FormControl.Static>
              {testResult.message && (
                <Alert
                  bsStyle={testResult.error ? 'danger' : 'success'}
                  title={testResult.error ? 'Error: ' : 'Success: '}>
                  {testResult.message}
                </Alert>
              )}
              <HelpBlock>Execute this Notification with a test Alert.</HelpBlock>
            </FormGroup>
          )}
          {isNew && (
            <EntityCreateShareFormGroup
              description="Search for a User or Team to add as collaborator on this notification."
              entityType="notification"
              entityTitle=""
              onSetEntityShare={handleEntityShareChange}
            />
          )}

          {!embedded && (
            <FormSubmit
              disabledSubmit={!isSubmitEnabled}
              submitButtonText={`${isNew ? 'Create' : 'Update'} notification`}
              onCancel={onCancel}
            />
          )}
        </form>
      </Col>
    </Row>
  );
};

export default EventNotificationForm;
