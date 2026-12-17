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
import styled, { css } from 'styled-components';
import type { DefaultTheme } from 'styled-components';

// Sized like the Bootstrap fields, so Mantine and Bootstrap fields line up in the same form.
const sizeStyles = (fontSize: string, paddingY: string, paddingX: string) => css`
  height: auto;
  min-height: 0;
  padding: ${paddingY} ${paddingX};
  font-size: ${fontSize};
`;

// Shared with `TextArea`.
export const fieldStyles = (theme: DefaultTheme) => css`
  ${sizeStyles(theme.fonts.size.body, `${theme.spacings.px.xs}px`, '12px')}
  line-height: ${theme.fonts.lineHeight.body};
  color: ${theme.colors.input.color};
  background-color: ${theme.colors.input.background};
  border-color: ${theme.colors.input.border};

  &::placeholder {
    color: ${theme.colors.input.placeholder};
  }

  &:focus {
    border-color: ${theme.colors.input.borderFocus};
    box-shadow: ${theme.colors.input.boxShadow};
  }

  &:disabled,
  &[readonly] {
    opacity: 1;
    background-color: ${theme.colors.input.backgroundDisabled};
    color: ${theme.colors.input.colorDisabled};
  }
`;

// Exported for the validation styles of `FormGroup`.
export const StyledTextInput = styled(Input)(
  ({ theme }) => css`
    > input {
      ${fieldStyles(theme)}
    }

    &[data-size='xs'] > input {
      ${sizeStyles(theme.fonts.size.small, '5px', '10px')}
    }

    &[data-size='lg'] > input {
      font-size: ${theme.fonts.size.large};
    }
  `,
);

// Maps a react-bootstrap `bsSize` to the matching `size`.
export const textInputSize = (bsSize: string) => {
  if (['xs', 'xsmall', 'sm', 'small'].includes(bsSize)) return 'xs';
  if (['lg', 'large'].includes(bsSize)) return 'lg';

  return 'sm';
};

type AriaAttributes = Pick<React.AriaAttributes, 'aria-describedby' | 'aria-invalid'>;

// Mantine overwrites a passed `aria-describedby` and `aria-invalid`, but applies `attributes` after them. Shared with `TextArea`.
export const fieldAttributes = (ariaAttributes: AriaAttributes) => {
  const passed = Object.fromEntries(Object.entries(ariaAttributes).filter(([, value]) => value !== undefined));

  return Object.keys(passed).length > 0 ? { input: passed } : undefined;
};

type Props = Omit<React.ComponentPropsWithoutRef<'input'>, 'size'> & {
  error?: boolean;
  size?: 'xs' | 'sm' | 'lg';
};

// `className` and `style` apply to the wrapper, so use them for layout only and style the field through props.
const TextInput = (
  {
    error = false,
    size = 'sm',
    type = 'text',
    'aria-describedby': ariaDescribedBy,
    'aria-invalid': ariaInvalid,
    ...props
  }: Props,
  ref: React.ForwardedRef<HTMLInputElement>,
) => (
  <StyledTextInput
    {...props}
    ref={ref}
    type={type}
    size={size}
    error={error}
    attributes={fieldAttributes({ 'aria-describedby': ariaDescribedBy, 'aria-invalid': ariaInvalid })}
  />
);

export default React.forwardRef(TextInput);
