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
import classNames from 'classnames';

import InputDescription from 'components/common/InputDescription';
import type { BsSize } from 'components/bootstrap/types';
import Radio from 'components/common/Radio';
import TextInput from 'components/common/TextInput';
import TextArea from 'components/common/TextArea';
import NativeSelect from 'components/common/NativeSelect';

import Checkbox from './Checkbox';
import ControlLabel from './ControlLabel';
import FormGroup from './FormGroup';
import InputGroup from './InputGroup';
import InputWrapper from './InputWrapper';

const SIZE_CLASS_SUFFIX = { large: 'lg', medium: 'md', small: 'sm', xsmall: 'xs' };

type InputProps = Omit<
  React.InputHTMLAttributes<HTMLInputElement> &
    Omit<React.TextareaHTMLAttributes<HTMLTextAreaElement>, 'onChange' | 'onBlur'>,
  'value'
> & {
  id?: string;
  type?: string;
  name?: string;
  label?: React.ReactElement | string;
  labelClassName?: string;
  bsSize?: BsSize;
  bsStyle?: 'success' | 'warning' | 'error';
  formGroupClassName?: string;
  inputDescClassName?: string;
  value?: string | number | boolean | string[];
  placeholder?: string;
  error?: React.ReactElement | string;
  help?: React.ReactElement | string;
  wrapperClassName?: string;
  wrapperAttributes?: React.HTMLAttributes<HTMLElement> & {
    'data-input-value'?: string | undefined;
  };
  addonAfter?: React.ReactElement | string;
  buttonAfter?: React.ReactElement | string;
  children?: any[] | React.ReactElement;
};

/*
 * Input adapter for react bootstrap.
 *
 * The form API in react-bootstrap 0.30 changed quite a lot. This component will serve as an adapter until our
 * code is adapted to the new API.
 *
 */
class Input extends React.Component<
  InputProps,
  {
    [key: string]: any;
  }
> {
  static defaultProps = {
    type: undefined,
    id: undefined,
    label: '',
    labelClassName: undefined,
    name: undefined,
    formGroupClassName: undefined,
    inputDescClassName: undefined,
    bsStyle: null,
    bsSize: undefined,
    value: undefined,
    placeholder: '',
    error: undefined,
    help: undefined,
    wrapperClassName: undefined,
    wrapperAttributes: undefined,
    addonAfter: null,
    buttonAfter: null,
    children: null,
  };

  private input: HTMLInputElement;

  getInputDOMNode = () => this.input;

  // eslint-disable-next-line react/no-unused-class-component-methods
  getValue = () => {
    const { type } = this.props;

    if (!type) {
      throw new Error('Cannot use getValue without specifying input type.');
    }

    switch (type) {
      case 'checkbox':
      case 'radio':
        return this.getInputDOMNode().checked;
      default:
        return this.getInputDOMNode().value;
    }
  };

  // eslint-disable-next-line react/no-unused-class-component-methods
  getChecked = () => this.getInputDOMNode().checked;

  // Callers also read textarea and select values through `getInputDOMNode`.
  _setInputRef = (ref: HTMLElement) => {
    this.input = ref as HTMLInputElement;
  };

  _renderFormGroup = (children) => {
    const {
      id,
      bsStyle,
      formGroupClassName,
      wrapperClassName,
      wrapperAttributes,
      inputDescClassName,
      label,
      labelClassName,
      error,
      help,
      buttonAfter,
      addonAfter,
    } = this.props;

    let input;

    if (addonAfter || buttonAfter) {
      input = (
        <InputGroup>
          {children}
          {buttonAfter && <InputGroup.Button>{buttonAfter}</InputGroup.Button>}
          {addonAfter && <InputGroup.Addon>{addonAfter}</InputGroup.Addon>}
        </InputGroup>
      );
    } else {
      input = children;
    }

    return (
      <FormGroup controlId={id} validationState={error ? 'error' : bsStyle} bsClass={formGroupClassName}>
        {label && <ControlLabel className={labelClassName}>{label}</ControlLabel>}
        <InputWrapper className={wrapperClassName} wrapperAttributes={wrapperAttributes}>
          {input}
          <InputDescription error={error} help={help} className={inputDescClassName} />
        </InputWrapper>
      </FormGroup>
    );
  };

  _renderCheckboxGroup = (controlProps) => {
    const {
      id,
      buttonAfter,
      bsStyle,
      formGroupClassName,
      inputDescClassName,
      wrapperClassName,
      wrapperAttributes,
      label,
      error,
      help,
    } = this.props;

    return (
      <FormGroup controlId={id} validationState={error ? 'error' : bsStyle} bsClass={formGroupClassName}>
        <InputWrapper className={wrapperClassName} wrapperAttributes={wrapperAttributes}>
          {buttonAfter ? (
            <InputGroup>
              <Checkbox
                ref={(ref) => {
                  this.input = ref;
                }}
                {...controlProps}>
                {label}
              </Checkbox>
              {buttonAfter && <InputGroup.Button>{buttonAfter}</InputGroup.Button>}
            </InputGroup>
          ) : (
            <Checkbox
              ref={(ref) => {
                this.input = ref;
              }}
              {...controlProps}>
              {label}
            </Checkbox>
          )}
          <InputDescription error={error} help={help} className={inputDescClassName} />
        </InputWrapper>
      </FormGroup>
    );
  };

  _renderRadioGroup = (controlProps) => {
    const {
      id,
      bsStyle,
      formGroupClassName,
      inputDescClassName,
      wrapperClassName,
      wrapperAttributes,
      label,
      error,
      help,
    } = this.props;

    return (
      <FormGroup controlId={id} validationState={error ? 'error' : bsStyle} bsClass={formGroupClassName}>
        <InputWrapper className={wrapperClassName} wrapperAttributes={wrapperAttributes}>
          <Radio
            ref={(ref) => {
              this.input = ref;
            }}
            {...controlProps}>
            {label}
          </Radio>
          <InputDescription error={error} help={help} className={inputDescClassName} />
        </InputWrapper>
      </FormGroup>
    );
  };

  render() {
    const {
      id,
      type,
      children,
      label,
      name,
      bsSize,
      // The following props need to be extracted even if they are not used
      // so they are not passed as control props to the input
      bsStyle: _bsStyle,
      formGroupClassName: _formGroupClassName,
      wrapperClassName: _wrapperClassName,
      wrapperAttributes: _wrapperAttributes,
      labelClassName: _labelClassName,
      inputDescClassName: _inputDescClassName,
      error: _error,
      help: _help,
      addonAfter: _addonAfter,
      buttonAfter: _buttonAfter,
      ...controlProps
    } = this.props;

    const commonProps = {
      type,
      label,
      name: name ?? id,
      ...controlProps,
    };

    // The props mix input and textarea attributes, which the untyped react-bootstrap FormControl used to accept.
    const fieldProps = {
      ...controlProps,
      id,
      name: name ?? id,
      className: classNames(controlProps.className, bsSize && `input-${SIZE_CLASS_SUFFIX[bsSize] ?? bsSize}`),
    } as React.AllHTMLAttributes<HTMLElement>;

    if (!type) {
      return this._renderFormGroup(children);
    }

    switch (type) {
      case 'text':
      case 'password':
      case 'email':
      case 'number':
      case 'tel':
        return this._renderFormGroup(<TextInput {...fieldProps} ref={this._setInputRef} type={type} />);
      case 'file':
        return this._renderFormGroup(<input {...fieldProps} ref={this._setInputRef} type="file" />);
      case 'textarea':
        return this._renderFormGroup(<TextArea {...fieldProps} ref={this._setInputRef} />);
      case 'select':
        return this._renderFormGroup(
          <NativeSelect {...fieldProps} ref={this._setInputRef}>
            {children}
          </NativeSelect>,
        );
      case 'checkbox':
        return this._renderCheckboxGroup(commonProps);
      case 'radio':
        return this._renderRadioGroup(commonProps);
      default:
        // eslint-disable-next-line no-console
        console.warn(`Unsupported input type ${type}`);
    }

    return null;
  }
}

export default Input;
