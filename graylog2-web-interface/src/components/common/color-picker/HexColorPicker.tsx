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
import { ColorPicker as MantineColorPicker } from '@mantine/core';
import chroma from 'chroma-js';

import Stack from 'components/common/Stack';
import TextInput from 'components/common/TextInput';

const HEX_COLOR = /^#?([0-9a-f]{3}|[0-9a-f]{6})$/i;

const normalizeHex = (value: string) => {
  const match = value.match(HEX_COLOR);

  return match ? chroma(`#${match[1]}`).hex() : undefined;
};

type Props = {
  color: string;
  onChange: (hex: string) => void;
  className?: string;
};

/**
 * Color picker with a saturation and hue slider and a hex input, for picking any color.
 */
const HexColorPicker = ({ color, onChange, className = undefined }: Props) => {
  const [inputValue, setInputValue] = useState(color);
  const pickerValue = normalizeHex(inputValue) ?? color;

  const onInputChange = (event: React.ChangeEvent<HTMLInputElement>) => {
    const { value } = event.target;
    setInputValue(value);

    const hex = normalizeHex(value);

    if (hex) {
      onChange(hex);
    }
  };

  return (
    <Stack gap="xs" className={className}>
      <MantineColorPicker format="hex" value={pickerValue} onChange={setInputValue} onChangeEnd={onChange} />
      <TextInput aria-label="Hex color" size="xs" value={inputValue} onChange={onInputChange} />
    </Stack>
  );
};

export default HexColorPicker;
