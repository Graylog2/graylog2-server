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
import type { ForwardedRef } from 'react';
import { useState, useEffect, useRef, forwardRef, useImperativeHandle } from 'react';
import isEqual from 'lodash/isEqual';

import BootstrapModalForm from 'components/bootstrap/BootstrapModalForm';
import { Collapsible } from 'components/common';
import { ConfigurationFormField, TitleField } from 'components/configurationforms';

import { FIELD_TYPES_WITH_ENCRYPTION_SUPPORT } from './types';
import type {
  ConfigurationFormData,
  ConfigurationField,
  ConfigurationFieldValue,
  EncryptedFieldValue,
  FieldValue,
  ConfigurationFieldWithEncryption,
} from './types';

type Props<Configuration extends object> = {
  cancelAction?: () => void;
  configFields?: {
    [key: string]: ConfigurationField;
  };
  children?: React.ReactNode;
  initialShow?: boolean;
  titleHelpText?: string;
  includeTitleField?: boolean;
  // When it returns a promise, the form stays open until the promise resolves, and stays open if it rejects, so that
  // the user can correct the values the server rejected.
  submitAction: (data: ConfigurationFormData<Configuration>) => void | PromiseLike<unknown>;
  title?: string | React.ReactNode | null;
  titleValue?: string;
  typeName?: string;
  values?: { [key: string]: any };
  wrapperComponent?: React.ComponentType<
    React.PropsWithChildren<{
      show: boolean;
      title: string | React.ReactNode | null;
      onCancel: () => void;
      onSubmitForm: () => void;
      submitButtonText: string;
      submitButtonDisabled?: boolean;
    }>
  >;
  submitButtonText?: string;
};

export type RefType<Configuration extends object> = {
  open: () => void;
  getValue: () => ConfigurationFormData<Configuration>;
};

const defaultConfigFields = {};
const defaultCancelAction = () => {};
const defaultInitialValues = {};

export const ADVANCED_SECTION_LABEL = 'Advanced configuration';

// Requests return a `CancellablePromise`, which implements `Promise` without extending it.
export const isPromiseLike = (value: unknown): value is PromiseLike<unknown> =>
  !!value && typeof (value as PromiseLike<unknown>).then === 'function';

const isEmptyValue = (value: unknown) =>
  value === undefined || value === null || value === '' || (Array.isArray(value) && value.length === 0);

/**
 * Whether the field is shown in the collapsed advanced section. A mandatory field without a default value needs a value
 * from the user, so it always stays in the main section.
 */
export const isAdvancedField = (field: ConfigurationField) =>
  !!field.is_advanced && (field.is_optional || !isEmptyValue(field.default_value));

const differsFromDefault = (field: ConfigurationField, value: unknown) => {
  const encryptedValue = value as EncryptedFieldValue<FieldValue>;

  if (encryptedValue && typeof encryptedValue === 'object' && encryptedValue.is_set !== undefined) {
    return encryptedValue.is_set;
  }

  if (isEmptyValue(value) && isEmptyValue(field.default_value)) {
    return false;
  }

  return value !== undefined && !isEqual(value, field.default_value);
};

const withDefaultValues = (configFields: { [key: string]: ConfigurationField }, values: { [key: string]: any }) => ({
  ...Object.fromEntries(Object.entries(configFields ?? {}).map(([name, field]) => [name, field.default_value])),
  ...values,
});

// The advanced section starts open when it holds a value that differs from its default, so that changed settings are
// not hidden.
const hasChangedAdvancedValue = (configFields: { [key: string]: ConfigurationField }, values: { [key: string]: any }) =>
  Object.entries(configFields).some(
    ([name, field]) => isAdvancedField(field) && differsFromDefault(field, values?.[name]),
  );

const ConfigurationForm = <Configuration extends object>(
  {
    cancelAction = defaultCancelAction,
    configFields = defaultConfigFields,
    children = null,
    titleHelpText = '',
    initialShow = false,
    includeTitleField = true,
    submitAction,
    title = null,
    titleValue: initialTitleValue = '',
    typeName = undefined,
    values: initialValues = defaultInitialValues,
    wrapperComponent: WrapperComponent = BootstrapModalForm as Props<Configuration>['wrapperComponent'],
    submitButtonText = undefined,
  }: Props<Configuration>,
  ref: React.ForwardedRef<RefType<Configuration>>,
) => {
  const [showConfigurationModal, setShowConfigurationModal] = useState(initialShow);
  const [titleValue, setTitleValue] = useState(initialTitleValue);
  const [values, setValues] = useState<{ [key: string]: any } | undefined>(() =>
    withDefaultValues(configFields, initialValues),
  );
  const [fieldStates, setFieldStates] = useState<{ [key: string]: any } | undefined>({});
  // The form is reset when it is opened or closed and when its fields or initial values change. This is done during
  // render, as React recommends for state that depends on props, instead of in an effect.
  const [resetDependencies, setResetDependencies] = useState({
    showConfigurationModal,
    configFields,
    initialValues,
    initialTitleValue,
  });
  const [advancedOpen, setAdvancedOpen] = useState(
    () => initialShow && hasChangedAdvancedValue(configFields, initialValues),
  );
  const [submitting, setSubmitting] = useState(false);
  // A new object for every rejection, so that the same field is focused again when it is rejected again.
  const [rejectedAdvancedField, setRejectedAdvancedField] = useState<{ key: string } | undefined>(undefined);
  const focusedRejection = useRef<{ key: string } | undefined>(undefined);
  const advancedSectionRef = useRef<HTMLDivElement>(null);

  const shownChanged = resetDependencies.showConfigurationModal !== showConfigurationModal;
  const resetValues =
    shownChanged ||
    resetDependencies.configFields !== configFields ||
    resetDependencies.initialValues !== initialValues;
  const resetTitle = shownChanged || resetDependencies.initialTitleValue !== initialTitleValue;

  if (resetValues || resetTitle) {
    setResetDependencies({ showConfigurationModal, configFields, initialValues, initialTitleValue });
  }

  if (resetValues) {
    setValues(withDefaultValues(configFields, initialValues));
    setFieldStates({});
  }

  if (resetTitle) {
    setTitleValue(initialTitleValue);
  }

  // The browser cannot show the validation message of a field in the collapsed section and blocks the submit without
  // any message. When such a field is invalid, the section opens and the message is shown once the field is visible.
  useEffect(() => {
    const section = advancedSectionRef.current;

    if (!section) {
      return undefined;
    }

    // Several fields can be invalid at once: only the first one is reported.
    let opening = false;
    const onInvalid = (event: Event) => {
      if (advancedOpen || opening) {
        return;
      }

      opening = true;
      setAdvancedOpen(true);
      const field = event.target as HTMLInputElement;
      window.setTimeout(() => field.reportValidity?.(), 0);
    };

    section.addEventListener('invalid', onInvalid, true);

    return () => section.removeEventListener('invalid', onInvalid, true);
  }, [advancedOpen, showConfigurationModal]);

  // Moves the focus to the advanced field the server rejected, once the section shows it.
  useEffect(() => {
    if (advancedOpen && rejectedAdvancedField && focusedRejection.current !== rejectedAdvancedField) {
      focusedRejection.current = rejectedAdvancedField;
      document.getElementById(`${typeName}-${rejectedAdvancedField.key}`)?.focus();
    }
  }, [advancedOpen, rejectedAdvancedField, typeName]);

  const getFormData = (): ConfigurationFormData<Configuration> => {
    const data: ConfigurationFormData<Configuration> = {
      type: typeName,
      configuration: {},
    };

    if (includeTitleField) {
      data.title = titleValue;
    }

    Object.keys(configFields).forEach((fieldName) => {
      data.configuration[fieldName] = values[fieldName] === undefined ? null : values[fieldName];
    });

    return data;
  };

  const sortByPosOrOptionality = (x1, x2) => {
    const DEFAULT_POSITION = 100; // corresponds to ConfigurationField.java
    const x1pos = configFields[x1.name].position || DEFAULT_POSITION;
    const x2pos = configFields[x2.name].position || DEFAULT_POSITION;

    let diff = x1pos - x2pos;

    if (!diff) {
      const isOptionalToNumber = (optional: boolean): number => (optional ? 1 : 0);

      diff =
        isOptionalToNumber(configFields[x1.name].is_optional) - isOptionalToNumber(configFields[x2.name].is_optional);
    }

    if (!diff) {
      // Sort equal fields stably
      diff = x1.pos - x2.pos;
    }

    return diff;
  };

  const fieldIsEncrypted = (configField: ConfigurationField): boolean => {
    const fieldSupportsEncryption = FIELD_TYPES_WITH_ENCRYPTION_SUPPORT.includes(
      configField.type as unknown as (typeof FIELD_TYPES_WITH_ENCRYPTION_SUPPORT)[number],
    );

    if (!fieldSupportsEncryption) {
      return false;
    }

    return (configField as ConfigurationFieldWithEncryption).is_encrypted;
  };

  const handleEncryptedFieldsBeforeSubmit = (data): ConfigurationFormData<Configuration> => {
    const configurationEntries = Object.entries(data.configuration).map(
      ([fieldName, fieldValue]: [string, ConfigurationFieldValue]) => {
        const configField = configFields[fieldName as string];
        const fieldState = fieldStates[fieldName as string];

        if (
          fieldIsEncrypted(configField) &&
          !fieldState?.dirty &&
          fieldValue &&
          (fieldValue as EncryptedFieldValue<FieldValue>).is_set !== undefined
        ) {
          return [fieldName, { keep_value: true }];
        }

        return [fieldName, fieldValue];
      },
    );

    return { ...data, configuration: Object.fromEntries(configurationEntries) };
  };

  const handleCancel = () => {
    setShowConfigurationModal(false);

    if (cancelAction) {
      cancelAction();
    }
  };

  const save = () => {
    if (submitting) {
      return;
    }

    const data = getFormData();
    const result = submitAction(handleEncryptedFieldsBeforeSubmit(data));

    if (!isPromiseLike(result)) {
      setShowConfigurationModal(false);

      return;
    }

    setSubmitting(true);
    result.then(
      () => {
        setSubmitting(false);
        setShowConfigurationModal(false);
      },
      (error: unknown) => {
        setSubmitting(false);

        // The server names a rejected field by its quoted key or label. When that field is in the collapsed section,
        // open it.
        const message = String((error as Error)?.message ?? error ?? '');
        const namesField = (key: string) =>
          message.includes(`"${key}"`) || message.includes(`"${configFields[key].human_name}"`);
        const rejectedKey = Object.keys(configFields).find(
          (key) => isAdvancedField(configFields[key]) && namesField(key),
        );

        if (rejectedKey) {
          setAdvancedOpen(true);
          setRejectedAdvancedField({ key: rejectedKey });
        }
      },
    );
  };

  useImperativeHandle(ref, () => ({
    open() {
      setAdvancedOpen(hasChangedAdvancedValue(configFields, initialValues));
      setSubmitting(false);
      setShowConfigurationModal(true);
    },
    getValue() {
      return getFormData();
    },
  }));

  const handleTitleChange = (_, value) => {
    setTitleValue(value);
  };

  const handleChange = (field: string, value: ConfigurationFieldValue, dirty: boolean = true) => {
    setValues({ ...values, ...{ [field]: value } });
    setFieldStates({ ...fieldStates, ...{ [field]: { dirty } } });
  };

  const renderConfigField = (configField, key, autoFocus) => {
    if (!values) return null;
    const value = values[key];

    return (
      <ConfigurationFormField
        key={key}
        typeName={typeName}
        configField={configField}
        configKey={key}
        configValue={value}
        autoFocus={autoFocus}
        dirty={fieldStates[key]?.dirty}
        onChange={handleChange}
      />
    );
  };

  let titleElement;

  if (includeTitleField) {
    titleElement = (
      <TitleField
        key={`${typeName}-title`}
        typeName={typeName}
        value={titleValue}
        onChange={handleTitleChange}
        helpText={titleHelpText}
      />
    );
  }

  const sortedConfigFieldKeys = Object.keys(configFields)
    .map((name, pos) => ({ name, pos }))
    .sort(sortByPosOrOptionality);

  const isAdvancedKey = (key: { name: string }) => isAdvancedField(configFields[key.name]);
  const basicConfigFieldKeys = sortedConfigFieldKeys.filter((key) => !isAdvancedKey(key));
  // The title gets the auto focus if there is one, otherwise the first field of the main section. Advanced fields are
  // collapsed by default, so they never get it.
  const autoFocusKey = includeTitleField ? undefined : basicConfigFieldKeys[0]?.name;

  const renderedConfigFields = basicConfigFieldKeys.map((key) =>
    renderConfigField(configFields[key.name], key.name, key.name === autoFocusKey),
  );

  const advancedConfigFieldKeys = sortedConfigFieldKeys.filter(isAdvancedKey);
  const renderedAdvancedConfigFields = advancedConfigFieldKeys.length > 0 && (
    <div ref={advancedSectionRef}>
      <Collapsible label={ADVANCED_SECTION_LABEL} opened={advancedOpen} onToggle={setAdvancedOpen} keepMounted>
        {advancedConfigFieldKeys.map((key) => renderConfigField(configFields[key.name], key.name, false))}
      </Collapsible>
    </div>
  );

  return (
    <WrapperComponent
      show={showConfigurationModal}
      title={title}
      onCancel={handleCancel}
      onSubmitForm={save}
      submitButtonText={submitButtonText}
      submitButtonDisabled={submitting}>
      <fieldset>
        <input type="hidden" name="type" value={typeName} />
        {children}
        {titleElement}
        {renderedConfigFields}
        {renderedAdvancedConfigFields}
      </fieldset>
    </WrapperComponent>
  );
};

export default forwardRef(ConfigurationForm) as <T extends object>(
  props: Props<T> & { ref?: ForwardedRef<RefType<T>> },
) => ReturnType<typeof ConfigurationForm>;
