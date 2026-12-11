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

import type { DropdownField as DropdownFieldType } from 'components/configurationforms/types';
import { Input } from 'components/bootstrap';
import Select from 'components/common/Select';
import { optionableLabel } from 'components/configurationforms/FieldHelpers';

type Props = {
  autoFocus?: boolean;
  field: DropdownFieldType;
  onChange: (title: string, value: string, dirty?: boolean) => void;
  title: string;
  typeName: string;
  value?: string;
  addPlaceholder?: boolean;
};

const DropdownField = ({
  autoFocus = false,
  field,
  onChange,
  title,
  typeName,
  value = '',
  addPlaceholder = false,
}: Props) => {
  const id = `${typeName}-${title}`;
  const options = Object.entries(field.additional_info.values).map(([optionValue, label]) => ({
    label,
    value: optionValue,
  }));

  return (
    <Input id={id} label={optionableLabel(field)} help={field.description}>
      <Select
        inputId={id}
        aria-label={optionableLabel(field)}
        name={`configuration[${title}]`}
        options={options}
        value={value}
        onChange={(newValue: string) => onChange(title, newValue)}
        placeholder={addPlaceholder ? `Select ${field.human_name || title}` : undefined}
        clearable={false}
        autoFocus={autoFocus}
        required={!field.is_optional}
      />
    </Input>
  );
};

export default DropdownField;
