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
import React, { createContext, memo } from 'react';
// eslint-disable-next-line no-restricted-imports
import { FormGroup as BootstrapFormGroup } from 'react-bootstrap';
import styled, { css } from 'styled-components';
import chroma from 'chroma-js';

import { CONTROL_CLASS as COMMON_SELECT_CONTROL_CLASS } from 'components/common/Select/index';
import { StyledTextArea } from 'components/common/TextArea';
import { StyledTextInput } from 'components/common/TextInput';

import { StyledAddon } from './InputGroup';

const StyledFormGroup = styled(BootstrapFormGroup)(({ theme, validationState }) => {
  const variant = validationState === 'error' ? 'danger' : validationState;

  if (!variant) {
    return undefined;
  }

  // Errors use the input error tokens: the border and the message in one red, the label keeps its color.
  // The global field styles handle the border, see "Luma input fields" in theme/GlobalThemeStyles.ts.
  if (validationState === 'error') {
    return css`
      &.has-error {
        .control-label,
        .radio,
        .checkbox,
        .radio-inline,
        .checkbox-inline,
        &.radio label,
        &.checkbox label,
        &.radio-inline label,
        &.checkbox-inline label {
          color: ${theme.colors.text.primary};
        }

        .help-block,
        .form-control-feedback {
          color: ${theme.colors.input.borderError};
        }

        .${COMMON_SELECT_CONTROL_CLASS} {
          border-color: ${theme.colors.input.borderError};
        }

        ${StyledAddon} {
          color: ${theme.colors.text.primary};
          border-color: ${theme.colors.input.borderError};
        }
      }
    `;
  }

  const text = theme.colors.variant.dark[variant];
  const border = theme.colors.variant.light[variant];
  const background = theme.colors.variant.lightest[variant];

  return css`
    &.has-${validationState} {
      .help-block,
      .control-label,
      .radio,
      .checkbox,
      .radio-inline,
      .checkbox-inline,
      &.radio label,
      &.checkbox label,
      &.radio-inline label,
      &.checkbox-inline label {
        color: ${text};
      }

      .${COMMON_SELECT_CONTROL_CLASS}, ${StyledTextInput} > input, ${StyledTextArea} > textarea {
        border-color: ${border};

        &:focus {
          border-color: ${border};
          box-shadow: 0 0 0 2px ${chroma(border).alpha(0.3).css()};
        }
      }

      ${StyledAddon} {
        color: ${text};
        background-color: ${background};
        border-color: ${border};
      }

      .form-control-feedback {
        color: ${text};
      }
    }
  `;
});

type Props = React.ComponentProps<typeof StyledFormGroup> & {
  children?: React.ReactNode;
  validationState?: 'error' | 'success' | 'warning';
};

export const FormGroupControlIdContext = createContext<string | undefined>(undefined);

const FormGroup = ({ children = undefined, validationState = null, controlId, ...props }: Props) => (
  <FormGroupControlIdContext.Provider value={controlId}>
    <StyledFormGroup validationState={validationState} controlId={controlId} {...props}>
      {children}
    </StyledFormGroup>
  </FormGroupControlIdContext.Provider>
);

export default memo(FormGroup);
