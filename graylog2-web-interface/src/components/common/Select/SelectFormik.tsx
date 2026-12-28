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
import { useField } from 'formik';

import Select from 'components/common/Select';
import { Input } from 'components/bootstrap';

type Props<T> = {
  name: string;
  options: Array<{ label: string; value: T }>;
  onChange?: (newValue: string) => void;
  label?: React.ReactElement | string;
  help?: React.ReactElement | string;
  // Shown instead of the field's validation error.
  error?: React.ReactElement | string;
  placeholder?: string;
  required?: boolean;
  disabled?: boolean;
  clearable?: boolean;
  menuPlacement?: 'bottom' | 'auto' | 'top';
  multi?: boolean;
  buttonAfter?: React.ReactElement;
  labelClassName?: string;
  wrapperClassName?: string;
};

function SelectFormik<T>({
  name,
  options,
  onChange = undefined,
  label = undefined,
  help = undefined,
  error = undefined,
  placeholder = undefined,
  required = false,
  disabled = false,
  clearable = true,
  menuPlacement = 'bottom',
  multi = false,
  buttonAfter = undefined,
  labelClassName = undefined,
  wrapperClassName = undefined,
}: Props<T>) {
  const [{ value }, { touched, error: fieldError }, { setValue, setTouched }] = useField(name);

  const handleChange = (newValue: string) => {
    setValue(multi ? newValue.split(',') : newValue);
    onChange?.(newValue);
  };

  return (
    <Input
      id={name}
      label={label}
      help={help}
      error={error ?? (touched ? fieldError : undefined)}
      buttonAfter={buttonAfter}
      labelClassName={labelClassName}
      wrapperClassName={wrapperClassName}>
      <Select
        inputId={name}
        aria-label={typeof label === 'string' ? label : name}
        name={name}
        multi={multi}
        onChange={handleChange}
        // react-select blurs right after a change; validating then would run on the previous value.
        onBlur={() => setTouched(true, false)}
        value={Array.isArray(value) ? value.join(',') : value}
        placeholder={placeholder}
        required={required}
        disabled={disabled}
        options={options}
        menuPlacement={menuPlacement}
        clearable={clearable}
      />
    </Input>
  );
}

export default SelectFormik;
