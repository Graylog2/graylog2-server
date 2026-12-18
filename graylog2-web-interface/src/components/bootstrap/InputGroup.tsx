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
import styled, { css } from 'styled-components';
import classNames from 'classnames';

import { StyledTextInput } from 'components/common/TextInput';

type BsSize = 'small' | 'large';

export const sizeClass = (bsClass: string, bsSize: BsSize | undefined) =>
  bsSize ? `${bsClass}-${bsSize === 'large' ? 'lg' : 'sm'}` : undefined;

// The Bootstrap classes keep the input group layout from `theme/bootstrap/input-groups.css`.
// Its rules for joined borders only target `.form-control`, so they are repeated for `TextInput`.
const StyledInputGroup = styled.span`
  > ${StyledTextInput}:not(:first-child) > input {
    border-top-left-radius: 0;
    border-bottom-left-radius: 0;
  }

  > ${StyledTextInput}:not(:last-child) > input {
    border-top-right-radius: 0;
    border-bottom-right-radius: 0;
  }
`;

export const StyledAddon = styled.span(
  ({ theme }) => css`
    color: ${theme.colors.input.color};
    background-color: ${theme.colors.input.background};
    border-color: ${theme.colors.input.border};
  `,
);

type PartProps = React.PropsWithChildren<
  React.ComponentPropsWithoutRef<'span'> & {
    bsClass?: string;
  }
>;

const Addon = ({ bsClass = 'input-group-addon', className = undefined, ...props }: PartProps) => (
  <StyledAddon className={classNames(bsClass, className)} {...props} />
);

const Button = ({ bsClass = 'input-group-btn', className = undefined, ...props }: PartProps) => (
  <span className={classNames(bsClass, className)} {...props} />
);

type Props = PartProps & {
  bsSize?: BsSize;
};

const InputGroup = ({ bsClass = 'input-group', bsSize = undefined, className = undefined, ...props }: Props) => (
  <StyledInputGroup className={classNames(bsClass, sizeClass(bsClass, bsSize), className)} {...props} />
);

InputGroup.Addon = Addon;
InputGroup.Button = Button;

/** @component */
export default InputGroup;
