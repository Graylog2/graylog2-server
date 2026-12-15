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

import { fieldStyles } from './TextInput';

// Exported for the validation styles of `FormGroup`.
export const StyledTextArea = styled(Input)(
  ({ theme }) => css`
    > textarea {
      ${fieldStyles(theme)}
      resize: vertical;
    }
  `,
);

type Props = React.ComponentPropsWithoutRef<'textarea'> & {
  error?: boolean;
};

// `className` and `style` apply to the wrapper, so use them for layout only and style the field through props.
const TextArea = (
  { error = false, 'aria-describedby': ariaDescribedBy, ...props }: Props,
  ref: React.ForwardedRef<HTMLTextAreaElement>,
) => (
  <StyledTextArea
    {...props}
    component="textarea"
    ref={ref}
    error={error}
    // Mantine overwrites a passed `aria-describedby`, but applies `attributes` after it.
    attributes={ariaDescribedBy ? { input: { 'aria-describedby': ariaDescribedBy } } : undefined}
  />
);

export default React.forwardRef(TextArea);
