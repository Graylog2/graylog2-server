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
import { Input } from '@mantine/core';
import { useTheme } from 'styled-components';

// Heights of the Bootstrap fields, so Mantine and Bootstrap fields line up in the same form.
const HEIGHTS = { xs: '29px', sm: '34px' };

type Props = Omit<React.ComponentPropsWithoutRef<'input'>, 'size'> & {
  error?: boolean;
  size?: 'xs' | 'sm';
};

const TextInput = (
  { error = false, size = 'sm', type = 'text', ...props }: Props,
  ref: React.ForwardedRef<HTMLInputElement>,
) => {
  const theme = useTheme();
  // Only set without an error, so Mantine's error colors apply.
  const colorVars = error
    ? {}
    : {
        '--input-bd': theme.colors.input.border,
        '--input-color': theme.colors.input.color,
        '--input-placeholder-color': theme.colors.input.placeholder,
      };

  return (
    <Input
      {...props}
      ref={ref}
      type={type}
      size={size}
      error={error}
      vars={() => ({
        wrapper: {
          '--input-height': HEIGHTS[size],
          '--input-fz': size === 'xs' ? theme.fonts.size.small : theme.fonts.size.body,
        },
      })}
      styles={{
        wrapper: {
          ...colorVars,
          '--input-bg': theme.colors.input.background,
          '--input-bd-focus': theme.colors.input.borderFocus,
          '--input-disabled-bg': theme.colors.input.backgroundDisabled,
          '--input-disabled-color': theme.colors.input.colorDisabled,
        },
      }}
    />
  );
};

export default React.forwardRef(TextInput);
