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
import styled, { css } from 'styled-components';
import chroma from 'chroma-js';
import classNames from 'classnames';

import { CONTROL_CLASS as COMMON_SELECT_CONTROL_CLASS } from 'components/common/Select/index';
import { StyledTextArea } from 'components/common/TextArea';
import { StyledTextInput } from 'components/common/TextInput';

import { StyledAddon, sizeClass } from './InputGroup';

type ValidationState = 'error' | 'success' | 'warning';

const StyledFormGroup = styled.div<{ $validationState: ValidationState | undefined }>(
  ({ theme, $validationState: validationState }) => {
    const variant = validationState === 'error' ? 'danger' : validationState;

    if (!variant) {
      return undefined;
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
            border-color: ${chroma(border).darken(0.1).toString()};
            box-shadow:
              inset 0 1px 1px rgb(0 0 0 / 7.5%),
              0 0 6px ${chroma(border).brighten(0.2).toString()};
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
  },
);

type Props = React.PropsWithChildren<
  React.ComponentPropsWithoutRef<'div'> & {
    bsClass?: string;
    bsSize?: 'small' | 'large';
    controlId?: string;
    validationState?: ValidationState | null;
  }
>;

export const FormGroupControlIdContext = createContext<string | undefined>(undefined);

// Keeps the Bootstrap classes (`form-group`, `has-error`, …), the form layout and other styles still rely on them.
const FormGroup = ({
  bsClass = 'form-group',
  bsSize = undefined,
  children = undefined,
  className = undefined,
  controlId = undefined,
  validationState = undefined,
  ...props
}: Props) => (
  <FormGroupControlIdContext.Provider value={controlId}>
    <StyledFormGroup
      {...props}
      $validationState={validationState ?? undefined}
      className={classNames(className, bsClass, sizeClass(bsClass, bsSize), {
        [`has-${validationState}`]: validationState,
      })}>
      {children}
    </StyledFormGroup>
  </FormGroupControlIdContext.Provider>
);

export default memo(FormGroup);
