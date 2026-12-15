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
import { SegmentedControl as MantineSegmentedControl } from '@mantine/core';
import { useTheme } from 'styled-components';
import type { MantineRadius, SegmentedControlItem } from '@mantine/core';

type Variant = 'info' | 'warning' | 'danger' | 'success' | 'primary' | 'default' | 'gray' | 'neutral';

type Props<OptionValue> = {
  data: Array<SegmentedControlItem & { value: OptionValue }>;
  defaultValue?: string;
  disabled?: boolean;
  onChange?: (value: OptionValue) => void;
  value?: OptionValue;
  className?: string;
  radius?: MantineRadius;
  color?: Variant;
  autoContrast?: boolean;
};

const SegmentedControl = <OptionValue extends string>({
  autoContrast = false,
  className = undefined,
  data,
  defaultValue = undefined,
  disabled = false,
  onChange = undefined,
  value = undefined,
  radius = 'xs',
  color = 'info',
}: Props<OptionValue>) => {
  const theme = useTheme();
  const handleChange = (newValue: string) => {
    const option = data.find((item) => item.value === newValue);

    if (option) onChange?.(option.value);
  };

  return (
    <MantineSegmentedControl
      color={color === 'neutral' ? theme.colors.gray[100] : theme.colors.variant[color]}
      autoContrast={color === 'neutral' ? true : autoContrast}
      className={className}
      data={data}
      defaultValue={defaultValue}
      radius={radius}
      disabled={disabled}
      value={value}
      onChange={handleChange}
      styles={{ label: { marginBottom: 0 } }}
    />
  );
};

export default SegmentedControl;
