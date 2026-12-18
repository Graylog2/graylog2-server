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
import type {
  Theme as SelectTheme,
  InputActionMeta,
  GroupBase,
  SelectInstance,
  ActionMeta,
  OptionProps,
  SingleValueProps,
  MultiValueGenericProps,
  InputProps,
} from 'react-select';
import ReactSelect, { components as Components, createFilter } from 'react-select';
import isEqual from 'lodash/isEqual';
import { matchSorter } from 'match-sorter';
import type { DefaultTheme } from 'styled-components';
import { useTheme } from 'styled-components';
import CreatableSelect from 'react-select/creatable';

import CustomMenuList from 'components/common/Select/CustomMenuList';
import Icon from 'components/common/Icon';
import { INPUT_BORDER_RADIUS } from 'theme/constants';

import AsyncCustomMenuList from './AsyncCustomMenuList';

export const CONTROL_CLASS = 'common-select-control';

type Option = { [key: string]: any };

export type SelectRef<O = unknown> = React.Ref<SelectInstance<O, boolean, GroupBase<O>>>;

const MultiValueRemove = ({
  children = undefined,
  ...props
}: React.ComponentProps<typeof Components.MultiValueRemove>) => (
  <Components.MultiValueRemove {...props}>{children}</Components.MultiValueRemove>
);

const IndicatorSeparator = () => null;

const DropdownIndicator = (props) => {
  const {
    children = <Icon size="md" name="arrow_drop_down" />,
    getStyles,
    innerProps: { ref, ...restInnerProps },
  } = props;

  return (
    <div style={getStyles('dropdownIndicator', props)} ref={ref} {...restInnerProps}>
      {children}
    </div>
  );
};

const Control = ({ children = undefined, ...props }: React.ComponentProps<typeof Components.Control>) => (
  <Components.Control {...props} className={CONTROL_CLASS}>
    {children}
  </Components.Control>
);

const CustomOption =
  <O extends Option>(optionRenderer: (option: O, isSelected: boolean) => React.ReactElement) =>
  ({ data, isSelected, ...props }: OptionProps<O, boolean>): React.ReactElement => (
    <Components.Option data={data} isSelected={isSelected} {...props}>
      {optionRenderer(data, isSelected)}
    </Components.Option>
  );

const CustomSingleValue =
  <O extends Option>(valueRenderer: (option: O) => React.ReactElement) =>
  ({ data, ...props }: SingleValueProps<O, boolean>) => (
    <Components.SingleValue data={data} {...props}>
      {valueRenderer(data)}
    </Components.SingleValue>
  );

const CustomMultiValueLabel =
  <O extends Option>(valueRenderer: (option: O) => React.ReactElement) =>
  ({ data, ...props }: MultiValueGenericProps<O, boolean>) => (
    <Components.MultiValueLabel data={data} {...props}>
      {valueRenderer(data)}
    </Components.MultiValueLabel>
  );

// Mantine modals close on Escape unless the focused element has this attribute, so Escape only closes an open menu.
const Input = (props: InputProps) => (
  <Components.Input {...props} data-mantine-stop-propagation={props.selectProps.menuIsOpen ? 'true' : undefined} />
);

const CustomInput = (inputProps: { [key: string]: any }) => (props: InputProps) => <Input {...props} {...inputProps} />;

const dropdownIndicator = (base, state) => ({
  ...base,
  padding: '0px',
  fontSize: '150%',
  marginRight: '1rem',
  transform: state.selectProps.menuIsOpen && 'rotate(180deg)',
});

const clearIndicator = (base) => ({
  ...base,
  padding: '5px',
});

const multiValue =
  ({ theme }) =>
  (base, state) => ({
    ...base,
    border: `1px solid ${state.option?.[state.data?.value]?.isFixed ? theme.colors.variant.lightest.default : theme.colors.variant.lighter.info}`,
    background: state.option?.[state.data?.value]?.isFixed
      ? theme.colors.input.background
      : theme.colors.variant.lightest.info,
    color: state.option?.[state.data?.value]?.isFixed ? theme.colors.input.colorDisabled : theme.colors.text.secondary,
  });

const multiValueLabel =
  ({ theme }) =>
  (base, state) => ({
    ...base,
    padding: '2px 5px',
    fontSize: theme.fonts.size.small,
    color: state.data?.isFixed ? theme.colors.text.secondary : theme.colors.text.primary,
  });

const multiValueRemove =
  ({ theme }) =>
  (base) => ({
    ...base,
    borderLeft: `1px solid ${theme.colors.variant.lighter.info}`,
    paddingLeft: '5px',
    paddingRight: '5px',
    borderRadius: '0',
  });

const controlSmall = {
  minHeight: '29px',
  height: '29px',
};

const controlNormal = {
  minHeight: '34px',
};

const menu = (base) => ({
  ...base,
  zIndex: 5,
});

const menuPortal = (base) => ({
  ...base,
  zIndex: 1061,
});

const singleValueAndPlaceholder =
  ({ theme }) =>
  (base) => ({
    ...base,
    lineHeight: '28px',
    fontFamily: theme.fonts.family.body,
    fontSize: theme.fonts.size.body,
    fontWeight: 400,
  });

const placeholderStyling =
  ({ theme }) =>
  (base) => ({
    ...base,
    color: theme.colors.input.placeholder,
    lineHeight: '28px',
    fontFamily: theme.fonts.family.body,
    fontSize: theme.fonts.size.body,
    fontWeight: 400,
    whiteSpace: 'nowrap',
    textOverflow: 'ellipsis',
    overflow: 'hidden',
    maxWidth: '100%',
    paddingRight: '20px',
  });

const controlFocus =
  ({ size, theme }) =>
  (base, { isFocused }) => {
    const borderWidth = isFocused ? 1 : base.borderWidth;
    const outline = isFocused ? 0 : base.outline;
    const boxShadow = isFocused ? theme.colors.input.boxShadow : null;
    const controlSize = size === 'small' ? controlSmall : controlNormal;

    return {
      ...base,
      ...controlSize,
      borderWidth,
      boxShadow,
      outline,
      borderRadius: INPUT_BORDER_RADIUS,
      alignItems: 'center',
    };
  };

const valueContainer =
  ({ size }) =>
  (base) => ({
    ...base,
    padding: size === 'small' ? '0 8px' : '2px 10px',
  });

type OverriddenComponents = {
  DropdownIndicator: React.ComponentType<any>;
  MultiValueRemove: React.ComponentType<any>;
  IndicatorSeparator: React.ComponentType<any>;
  Control: React.ComponentType<any>;
  Input: React.ComponentType<any>;
};

const _components: OverriddenComponents = {
  DropdownIndicator,
  MultiValueRemove,
  IndicatorSeparator,
  Control,
  Input,
};

const _styles = ({ size, theme }) => ({
  dropdownIndicator,
  clearIndicator,
  multiValue: multiValue({ theme }),
  multiValueLabel: multiValueLabel({ theme }),
  multiValueRemove: multiValueRemove({ theme }),
  menu,
  menuPortal,
  singleValue: singleValueAndPlaceholder({ theme }),
  placeholder: placeholderStyling({ theme }),
  control: controlFocus({ size, theme }),
  valueContainer: valueContainer({ size }),
});

type ComponentsProp = {
  MultiValueLabel?: React.ComponentType<any>;
  SelectContainer?: React.ComponentType<any>;
  MultiValueRemove?: React.ComponentType<any>;
};

export type Props<OptionValue, O extends Option = Option> = {
  // The placeholder will be used by default for the aria label.
  'aria-label'?: string;
  addLabelText?: string;
  allowCreate?: boolean;
  autoFocus?: boolean;
  className?: string;
  clearable?: boolean;
  components?: ComponentsProp | null | undefined;
  delimiter?: string;
  disabled?: boolean;
  displayKey?: string;
  forwardedRef?: SelectRef<O>;
  id?: string;
  ignoreAccents?: boolean;
  inputId?: string;
  inputProps?: { [key: string]: any };
  isLoading?: boolean;
  multi?: boolean;
  maxMenuHeight?: number;
  menuPlacement?: 'bottom' | 'auto' | 'top';
  menuIsOpen?: boolean;
  name?: string;
  openMenuOnFocus?: boolean;
  onBlur?: (event: React.FocusEvent<HTMLInputElement>) => void;
  onChange: (value: OptionValue, actionMeta?: ActionMeta<O>) => void;
  onReactSelectChange?: (option: O | ReadonlyArray<O>) => void;
  onMenuClose?: () => void;
  optionRenderer?: (option: O, isSelected?: boolean) => React.ReactElement;
  options: Array<O>;
  placeholder?: string;
  persistSelection?: boolean;
  size?: 'normal' | 'small';
  styles?: any;
  theme: DefaultTheme;
  required?: boolean;
  value?: OptionValue;
  valueKey?: string;
  valueRenderer?: (option: O) => React.ReactElement;
  async?: boolean;
  total?: number;
  onInputChange?: (newValue: string, actionMeta: InputActionMeta) => void;
  /** Controls the typed text. When omitted, the input manages its own. */
  inputValue?: string;
  loadOptions?: () => void;
};

type CustomComponents = {
  Input?: React.ComponentType<any>;
  Option?: React.ComponentType<any>;
  SingleValue?: React.ComponentType<any>;
};

type State = {
  customComponents: CustomComponents;
  value: any;
  inputValue: string;
};

/**
 * The option filtering `Select` applies to typed text. Exported so a caller can ask the same
 * question: matchSorter also matches subsequences and acronyms, unlike a substring test.
 */
export const matchOptions = <O extends Option>(
  options: ReadonlyArray<O>,
  query: string,
  { displayKey = 'label', ignoreAccents = true }: { displayKey?: string; ignoreAccents?: boolean } = {},
): Array<O> => matchSorter(options, query, { keys: [displayKey, 'label'], keepDiacritics: !ignoreAccents });

const getCustomComponents = <O extends Option>(
  inputProps?: { [key: string]: any },
  optionRenderer?: (option: O, isSelected?: boolean) => React.ReactElement,
  valueRenderer?: (option: O) => React.ReactElement,
  async?: boolean,
) => {
  const customComponents: { [key: string]: any } = {};

  if (inputProps) {
    customComponents.Input = CustomInput(inputProps);
  }

  if (optionRenderer) {
    customComponents.Option = CustomOption(optionRenderer);
  }

  if (valueRenderer) {
    customComponents.SingleValue = CustomSingleValue(valueRenderer);
    customComponents.MultiValueLabel = CustomMultiValueLabel(valueRenderer);
  }

  customComponents.MenuList = async ? AsyncCustomMenuList : CustomMenuList;

  return customComponents;
};

class Select<OptionValue, O extends Option = Option> extends React.Component<Props<OptionValue, O>, State> {
  static defaultProps = {
    'aria-label': undefined,
    addLabelText: undefined,
    allowCreate: false,
    autoFocus: false,
    className: undefined,
    clearable: true,
    components: null,
    delimiter: ',',
    disabled: false,
    displayKey: 'label',
    persistSelection: true,
    id: undefined,
    ignoreAccents: true,
    inputId: undefined,
    onBlur: undefined,
    inputProps: undefined,
    isLoading: undefined,
    multi: false,
    menuIsOpen: undefined,
    name: undefined,
    openMenuOnFocus: undefined,
    onReactSelectChange: undefined,
    onMenuClose: undefined,
    optionRenderer: undefined,
    placeholder: undefined,
    required: false,
    size: 'normal',
    styles: undefined,
    value: undefined,
    valueKey: 'value',
    valueRenderer: undefined,
    menuPlacement: 'auto',
    maxMenuHeight: 300,
    async: false,
    total: 0,
    onInputChange: undefined,
    inputValue: undefined,
    loadOptions: undefined,
    forwardedRef: undefined,
  };

  constructor(props: Props<OptionValue, O>) {
    super(props);
    const { inputProps, optionRenderer, value, valueRenderer, async } = props;

    this.state = {
      customComponents: getCustomComponents(inputProps, optionRenderer, valueRenderer, async),
      value,
      inputValue: '',
    };
  }

  UNSAFE_componentWillReceiveProps(nextProps) {
    const { inputProps, optionRenderer, value, valueRenderer, async } = this.props;

    if (value !== nextProps.value) {
      this.setState({ value: nextProps.value });
    }

    if (
      !isEqual(inputProps, nextProps.inputProps) ||
      optionRenderer !== nextProps.optionRenderer ||
      valueRenderer !== nextProps.valueRenderer
    ) {
      this.setState({
        customComponents: getCustomComponents(inputProps, optionRenderer, valueRenderer, async),
      });
    }
  }

  _extractOptionValue = (onChangeValue: O | ReadonlyArray<O>) => {
    const { multi, valueKey, delimiter } = this.props;

    if (onChangeValue) {
      return multi && Array.isArray(onChangeValue)
        ? onChangeValue.map((i) => i[valueKey]).join(delimiter)
        : onChangeValue[valueKey || ''];
    }

    return '';
  };

  _onChange = (selectedOption: O | ReadonlyArray<O>, actionMeta: ActionMeta<O>) => {
    let value = this._extractOptionValue(selectedOption);

    if (['remove-value', 'pop-value'].includes(actionMeta.action)) {
      const removed = actionMeta.removedValue;
      if (removed?.isFixed) {
        const fixed = (this.state.value || []).filter((o) => o.isFixed);
        value = [...fixed, ...selectedOption.filter((o) => !o.isFixed)];
      }
    }

    if (this.props.persistSelection) {
      this.setState({ value: value });
    }
    const { onChange = () => {} } = this.props;

    onChange(value, actionMeta);
  };

  // Using ReactSelect.Creatable now needs to get values as objects or they are not display
  // This method takes care of formatting a string value into options react-select supports.
  // Options for created or unknown values only carry the display and value key.
  _createOption = (value: unknown, label: string) => {
    const { displayKey, valueKey } = this.props;

    return { [displayKey]: label, [valueKey]: value } as O;
  };

  _formatInputValue = (value: OptionValue): Array<O> => {
    const { options, valueKey, delimiter, allowCreate, async } = this.props;

    if (value === undefined || value === null || (typeof value === 'string' && value === '')) {
      return [];
    }

    if (Array.isArray(value)) {
      return value;
    }

    if ((allowCreate || async) && typeof value === 'string') {
      return value.split(delimiter).map((optionValue: string) => {
        const option = options.find((o) => o[valueKey] === optionValue);

        return option ?? this._createOption(optionValue, optionValue);
      });
    }

    return (typeof value === 'string' ? (value ?? '').split(delimiter) : [value]).map((v) => {
      const availableOption = options.find((option) => option[valueKey || ''] === v);

      return availableOption ?? this._createOption(value, String(value));
    });
  };

  _selectTheme = (defaultTheme: SelectTheme) => {
    const { theme } = this.props;

    return {
      ...defaultTheme,
      colors: {
        ...defaultTheme.colors,
        primary: theme.colors.input.borderFocus,
        primary75: theme.colors.variant.light.default,
        primary50: theme.colors.variant.lighter.default,
        primary25: theme.colors.variant.lightest.default,
        danger: theme.colors.variant.darker.info,
        dangerLight: theme.colors.variant.lighter.info,
        neutral0: theme.colors.input.background,
        neutral5: theme.colors.input.backgroundDisabled,
        neutral10: theme.colors.variant.lightest.info,
        neutral20: theme.colors.input.border,
        neutral30: theme.colors.gray[70],
        neutral40: theme.colors.gray[60],
        neutral50: theme.colors.gray[50],
        neutral60: theme.colors.gray[40],
        neutral70: theme.colors.gray[30],
        neutral80: theme.colors.gray[20],
        neutral90: theme.colors.gray[10],
      },
    };
  };

  createCustomFilter = () => {
    const { ignoreAccents } = this.props;

    return createFilter({
      ignoreAccents,
      stringify: (option: { label: unknown }) => String(option.label),
    });
  };

  _onInputChange = (newValue: string, actionMeta: InputActionMeta) => {
    this.setState({ inputValue: newValue });
    const { onInputChange } = this.props;
    if (onInputChange) onInputChange(newValue, actionMeta);
  };

  render() {
    const {
      allowCreate = false,
      displayKey,
      components,
      valueKey,
      onReactSelectChange,
      size,
      theme,
      ignoreAccents,
    } = this.props;
    const { customComponents, value, inputValue: uncontrolledInputValue } = this.state;
    // A caller passing `inputValue` owns the typed text.
    const inputValue = this.props.inputValue ?? uncontrolledInputValue;

    const formattedValue = this._formatInputValue(value);

    const {
      multi: isMulti,
      disabled: isDisabled,
      clearable: isClearable,
      // eslint-disable-next-line @typescript-eslint/no-unused-vars
      inputProps, // Do not pass down prop
      // eslint-disable-next-line @typescript-eslint/no-unused-vars
      optionRenderer, // Do not pass down prop
      // eslint-disable-next-line @typescript-eslint/no-unused-vars
      valueRenderer, // Do not pass down prop
      async,
      total,
      // eslint-disable-next-line @typescript-eslint/no-unused-vars
      onInputChange, // Do not pass down prop — routed through _onInputChange
      loadOptions,
      'aria-label': ariaLabel,
      placeholder,
      styles,
      options: rawOptions,
      ...rest
    } = this.props;
    const customFilter = this.createCustomFilter();

    const sortedOptions =
      !async && inputValue ? matchOptions(rawOptions, inputValue, { displayKey, ignoreAccents }) : rawOptions;

    const mergedComponents = {
      ..._components,
      ...components,
      ...customComponents,
    };

    const selectProps: (
      | React.ComponentProps<typeof ReactSelect<O, boolean>>
      | React.ComponentProps<typeof CreatableSelect<O, boolean>>
    ) & {
      async: boolean;
      loadOptions: () => void;
      total: number;
    } = {
      ...rest,
      options: sortedOptions,
      onChange: onReactSelectChange || this._onChange,
      onInputChange: this._onInputChange,
      inputValue,
      'aria-label': ariaLabel ?? placeholder,
      placeholder,
      async,
      isMulti,
      isDisabled,
      isClearable,
      loadOptions,
      getOptionLabel: (option: { label?: string }) => option[displayKey] || option.label,
      getOptionValue: (option) => {
        const v = option[valueKey];

        return typeof v === 'object' && v !== null ? JSON.stringify(v) : String(v ?? '');
      },
      filterOption: async ? customFilter : null,
      components: mergedComponents,
      menuPortalTarget: document.body,
      isOptionDisabled: (option: { disabled?: boolean }) => !!option.disabled,
      styles: { ..._styles({ size, theme }), ...styles },
      theme: this._selectTheme,
      total,
      value: formattedValue,
    };

    if (allowCreate) {
      return <CreatableSelect ref={rest.forwardedRef} {...selectProps} />;
    }

    return <ReactSelect ref={rest.forwardedRef} {...selectProps} />;
  }
}

export type SelectProps<OptionValue = any, O extends Option = Option> = Omit<Props<OptionValue, O>, 'theme'>;

const ThemedSelect = <OptionValue = any, O extends Option = Option>(props: SelectProps<OptionValue, O>) => {
  const theme = useTheme();

  return <Select<OptionValue, O> {...props} theme={theme} />;
};

export default ThemedSelect;
