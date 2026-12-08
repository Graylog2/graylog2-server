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

import { Alert } from 'components/bootstrap';
import { FormField } from 'components/common';
import BootstrapModalForm from 'components/bootstrap/BootstrapModalForm';
import type { IndexSet } from 'stores/indices/IndexSetsStore';
import { saveFieldLimitAndRotate } from 'components/indices/helpers/indexSetMaintenanceActions';
import { FieldLimitWarning } from 'components/indices/FieldLimitSettings';
import { DEFAULT_FIELD_LIMIT, MAX_FIELD_LIMIT, extractFieldLimitErrors } from 'components/indices/helpers/fieldLimit';

type Props = {
  indexSet: IndexSet;
  onClose: () => void;
};

const IncreaseFieldLimitDialog = ({ indexSet, onClose }: Props) => {
  const queryClient = useQueryClient();
  const [fieldLimit, setFieldLimit] = useState<string>(String(indexSet.field_limit ?? DEFAULT_FIELD_LIMIT));
  const [fieldError, setFieldError] = useState<string | null>(null);
  const [requestFailed, setRequestFailed] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const onSubmit = async () => {
    setFieldError(null);
    setRequestFailed(false);
    setIsSubmitting(true);

    try {
      await saveFieldLimitAndRotate(indexSet, Number(fieldLimit));
      await queryClient.invalidateQueries({ queryKey: ['indexSet'] });
      onClose();
    } catch (error) {
      await queryClient.invalidateQueries({ queryKey: ['indexSet'] });
      const limitError = extractFieldLimitErrors(error).field_limit;

      if (limitError) {
        setFieldError(limitError);
      } else {
        setRequestFailed(true);
      }
    }

    setIsSubmitting(false);
  };

  return (
    <BootstrapModalForm
      show
      title="Raise max field count and rotate"
      submitButtonText="Save and rotate"
      submitButtonDisabled={isSubmitting || !!fieldError}
      onCancel={onClose}
      onSubmitForm={onSubmit}>
      <FormField
        id="increase-field-limit"
        type="number"
        label="Max field count"
        value={fieldLimit}
        onChange={(event: React.ChangeEvent<HTMLInputElement>) => {
          setFieldLimit(event.target.value);
          setFieldError(null);
        }}
        help={`Values from ${DEFAULT_FIELD_LIMIT} to ${MAX_FIELD_LIMIT} are allowed.`}
        error={fieldError}
        required
        autoFocus
      />
      <FieldLimitWarning showRotateHint={false} />
      <Alert bsStyle="info">
        Confirming saves the new max field count and rotates the active write index of this index set right away. Lower
        the limit again once the cause of the field growth is fixed.
      </Alert>
      {requestFailed && (
        <Alert bsStyle="danger">
          The max field count could not be saved, or the index set could not be rotated. Try again.
        </Alert>
      )}
    </BootstrapModalForm>
  );
};

export default IncreaseFieldLimitDialog;
