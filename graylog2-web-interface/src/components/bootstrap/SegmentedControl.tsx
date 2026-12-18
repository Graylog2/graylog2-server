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
import styled, { css, useTheme } from 'styled-components';
import type { MantineRadius, SegmentedControlItem } from '@mantine/core';

import { HOVER_TRANSITION } from 'theme/constants';

import { BUTTON_HEIGHTS } from './Button';
import { TEXT_BOX_TRIM } from './TrimmedText';

export const SEGMENTED_CONTROL_SIZES = ['sm', 'md', 'lg'] as const;
type Size = (typeof SEGMENTED_CONTROL_SIZES)[number];

// The track is as tall as a button of the same size. The options sit inside it with a 2px inset.
const INSET_PX = 2;

// Luma spec: the selected option uses the content background on a light gray track (see below).
// Unselected labels use the secondary text color, the selected label the primary text color.
const StyledSegmentedControl = styled(MantineSegmentedControl)(
  ({ theme }) => css`
    && {
      background-color: ${theme.colors.segmentedControl.trackBackground};
    }

    && .mantine-SegmentedControl-label {
      color: ${theme.colors.text.secondary};
      transition: color ${HOVER_TRANSITION};

      font-weight: normal;
    }

    /* Luma spec: the selected option has a fixed 3px radius, whatever the track radius. */
    && .mantine-SegmentedControl-indicator {
      border-radius: 3px;
    }

    /* Centers the letters vertically, see TrimmedText. */
    && .mantine-SegmentedControl-innerLabel {
      text-box: ${TEXT_BOX_TRIM};
    }

    && .mantine-SegmentedControl-label[data-active],
    && .mantine-SegmentedControl-label:not([data-disabled]):hover {
      color: ${theme.colors.text.primary};
    }

    /* Disabled components always use the disabled text color, the selected option included. */
    && .mantine-SegmentedControl-label[data-disabled] {
      color: ${theme.colors.text.disabled};
    }
  `,
);

type Props<OptionValue> = {
  data: Array<SegmentedControlItem & { value: OptionValue }>;
  defaultValue?: string;
  disabled?: boolean;
  onChange?: (value: OptionValue) => void;
  value?: OptionValue;
  className?: string;
  radius?: MantineRadius;
  /** Matches the button sizes: the track has the height and font size of a button of the same size. */
  size?: Size;
};

const SegmentedControl = <OptionValue extends string>({
  className = undefined,
  data,
  defaultValue = undefined,
  disabled = false,
  onChange = undefined,
  value = undefined,
  radius = 'xxs',
  size = 'md',
}: Props<OptionValue>) => {
  const theme = useTheme();
  const handleChange = (newValue: string) => {
    const option = data.find((item) => item.value === newValue);

    if (option) onChange?.(option.value);
  };

  return (
    <StyledSegmentedControl
      color={theme.colors.surfaces[2]}
      className={className}
      data={data}
      defaultValue={defaultValue}
      radius={radius}
      size={size}
      disabled={disabled}
      value={value}
      onChange={handleChange}
      withItemsBorders={false}
      // Luma spec: 2px inset around the options, 2px gap between them, 16px left and right padding in each option.
      // The size prop sets the button font size; the options fill the track height minus the inset, text centered.
      styles={{
        root: { padding: INSET_PX, gap: INSET_PX },
        label: {
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          height: `calc(${BUTTON_HEIGHTS[size]} - ${2 * INSET_PX}px)`,
          marginBottom: 0,
          paddingBlock: 0,
          paddingInline: '16px',
        },
      }}
    />
  );
};

export default SegmentedControl;
