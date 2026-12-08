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

import { StaticFields } from '@graylog/server-api';

import { BootstrapModalForm } from 'components/bootstrap';
import { FormField } from 'components/common';
import type { Input as InputType } from 'components/messageloaders/Types';
import UserNotification from 'util/UserNotification';
import { KEY_PREFIX } from 'hooks/usePaginatedInputs';

type Props = {
  input: InputType;
  setShowModal: (show: boolean) => void;
};

const StaticFieldForm = ({ input, setShowModal }: Props) => {
  const [fieldName, setFieldName] = useState<string>('');
  const [fieldValue, setFieldValue] = useState<string>('');
  const queryClient = useQueryClient();

  const addStaticField = () => {
    StaticFields.create(input.id, { key: fieldName, value: fieldValue }).then(
      () => {
        UserNotification.success(`Static field '${fieldName}' added to '${input.title}' successfully`);
        setShowModal(false);
        queryClient.invalidateQueries({ queryKey: KEY_PREFIX });
      },
      (error) => {
        UserNotification.error(
          `Adding static field to input failed with: ${error}`,
          `Could not add static field to input '${input.title}'`,
        );
      },
    );
  };

  const handleFieldChange = (name: string, event: React.ChangeEvent<HTMLInputElement>) => {
    const { value } = event.target;

    if (name === 'name') {
      setFieldName(value);
    }

    if (name === 'value') {
      setFieldValue(value);
    }
  };

  return (
    <BootstrapModalForm
      show
      title="Add static field"
      submitButtonText="Add field"
      onCancel={() => {
        setShowModal(false);
      }}
      onSubmitForm={addStaticField}>
      <p>
        Define a static field that is added to every message that comes in via this input. The field is not overwritten
        If the message already has that key. Key must only contain alphanumeric characters or underscores and not be a
        reserved field.
      </p>
      <FormField
        type="text"
        value={fieldName}
        onChange={(event) => {
          handleFieldChange('name', event);
        }}
        id="field-name"
        label="Field name"
        required
        pattern="[A-Za-z0-9_]*"
        title="Should consist only of alphanumeric characters and underscores."
      />
      <FormField
        value={fieldValue}
        onChange={(event) => {
          handleFieldChange('value', event);
        }}
        type="text"
        id="field-value"
        label="Field value"
        required
      />
    </BootstrapModalForm>
  );
};

export default StaticFieldForm;
