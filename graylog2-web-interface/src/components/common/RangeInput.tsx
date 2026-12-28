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
import { RangeSlider, Slider } from '@mantine/core';
import isEqual from 'lodash/isEqual';
import styled, { css } from 'styled-components';

import { Input } from 'components/bootstrap';

type Value = number | Array<number>;

const SliderContainer = styled.div(
  ({ theme }) => css`
    min-width: 10rem;
    padding: ${theme.spacings.xl} 0 ${theme.spacings.md};
  `,
);

type Props = {
  id: string;
  label?: string;
  help?: string | React.ReactElement;
  error?: string;
  bsStyle?: 'success' | 'warning' | 'error';
  labelClassName?: string;
  wrapperClassName?: string;
  value: Value;
  min?: number;
  max?: number;
  step?: number;
  disabled?: boolean;
  onChange?: (value: Value) => void;
  onAfterChange?: (value: Value) => void;
};

const RangeInput = ({
  id,
  label = undefined,
  help = undefined,
  error = undefined,
  bsStyle = undefined,
  labelClassName = undefined,
  wrapperClassName = undefined,
  value,
  min = undefined,
  max = undefined,
  step = undefined,
  disabled = undefined,
  onChange = undefined,
  onAfterChange = undefined,
}: Props) => {
  const [currentValue, setCurrentValue] = useState<Value>(value);
  const [previousValue, setPreviousValue] = useState<Value>(value);

  if (!isEqual(previousValue, value)) {
    setPreviousValue(value);
    setCurrentValue(value);
  }

  const handleChange = (newValue: Value) => {
    setCurrentValue(newValue);
    onChange?.(newValue);
  };

  const sliderProps = { name: id, min, max, step, disabled, labelAlwaysOn: true, onChangeEnd: onAfterChange };

  return (
    <Input
      labelClassName={labelClassName}
      id={id}
      wrapperClassName={wrapperClassName}
      help={help}
      bsStyle={bsStyle}
      error={error}
      label={label}>
      <SliderContainer>
        {Array.isArray(currentValue) ? (
          <RangeSlider
            {...sliderProps}
            minRange={0}
            value={[currentValue[0], currentValue[1]]}
            onChange={handleChange}
          />
        ) : (
          <Slider {...sliderProps} value={currentValue} onChange={handleChange} />
        )}
      </SliderContainer>
    </Input>
  );
};

export default RangeInput;
