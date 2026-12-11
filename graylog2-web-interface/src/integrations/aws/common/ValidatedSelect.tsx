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
import React from 'react';

import { Input } from 'components/bootstrap';
import Select from 'components/common/Select';

import { Label } from './ValidatedInput';

type Props = {
  id: string;
  label: string;
  options: Array<{ label: string; value: string }>;
  // The form state handlers of the AWS integration take a change event and read the field from its target.
  onChange: (event: { target: { name: string; value: string } }) => void;
  fieldData?: {
    error?: string;
    dirty?: boolean;
    value?: string;
  };
  help?: string;
  placeholder?: string;
  disabled?: boolean;
  required?: boolean;
};

const ValidatedSelect = ({
  id,
  label,
  options,
  onChange,
  fieldData = {},
  help = '',
  placeholder = undefined,
  disabled = false,
  required = false,
}: Props) => {
  const { dirty, error, value } = fieldData;

  return (
    <Input
      id={id}
      label={<Label label={label} error={error} />}
      help={help}
      bsStyle={(error && dirty && 'error') || undefined}>
      <Select
        inputId={id}
        aria-label={label}
        name={id}
        options={options}
        value={value}
        onChange={(newValue: string) => onChange({ target: { name: id, value: newValue } })}
        placeholder={placeholder}
        clearable={!required}
        disabled={disabled}
        required={required}
      />
    </Input>
  );
};

export default ValidatedSelect;
