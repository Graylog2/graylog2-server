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
import React, { useMemo, useState, useCallback } from 'react';
import moment from 'moment';
import { Formik, Form, Field } from 'formik';
import type { FormikHelpers } from 'formik';
import styled, { css } from 'styled-components';
import deburr from 'lodash/deburr';
import isEmpty from 'lodash/isEmpty';
import { PluginStore } from 'graylog-web-plugin/plugin';

import useIndexSetTemplateDefaults from 'components/indices/IndexSetTemplates/hooks/useIndexSetTemplateDefaults';
import AppConfig from 'util/AppConfig';
import { ConfirmDialog, FormikInput, FormSubmit, Section, Spinner, TimeUnitInput } from 'components/common';
import HideOnCloud from 'util/conditional/HideOnCloud';
import { Alert, Col, Row } from 'components/bootstrap';
import type { Input } from 'components/bootstrap';
import 'components/indices/rotation';
import 'components/indices/retention';
import { prepareDataTieringConfig, prepareDataTieringInitialValues } from 'components/indices/data-tiering';
import type { IndexSet, IndexSetFormValues } from 'stores/indices/IndexSetsStore';
import type {
  RotationStrategyConfig,
  RetentionStrategyConfig,
  RetentionStrategyContext,
  Strategies,
} from 'components/indices/Types';
import IndexRetentionProvider from 'components/indices/contexts/IndexRetentionProvider';
import useHistory from 'routing/useHistory';
import IndexSetProfileConfiguration from 'components/indices/IndexSetProfileConfiguration';
import FieldLimitSettings from 'components/indices/FieldLimitSettings';
import {
  extractFieldLimitErrors,
  isFieldLimitAllowed,
  isIlluminateTemplateType,
  prepareFieldLimitValues,
} from 'components/indices/helpers/fieldLimit';
import type { FieldLimitErrors } from 'components/indices/helpers/fieldLimit';
import useFeature from 'hooks/useFeature';
import useIndexSet from 'components/indices/hooks/useIndexSet';
import isIndexFieldTypeChangeAllowed from 'components/indices/helpers/isIndexFieldTypeChangeAllowed';
import useProductName from 'brand-customization/useProductName';
import HiddenFieldWrapper from 'components/indices/IndexSetConfigurationForm/HiddenFieldWrapper';
import IndexSetReadOnlyConfiguration from 'components/indices/IndexSetConfigurationForm/IndexSetReadOnlyConfiguration';
import IndexSetRotationRetentionConfigurationSection from 'components/indices/IndexSetConfigurationForm/IndexSetRotationRetentionConfigurationSection';
import usePermissions from 'hooks/usePermissions';
import { parseFieldRestrictions } from 'components/indices/helpers/fieldRestrictions';

type Props = {
  cancelLink: string;
  create?: boolean;
  indexSet?: IndexSet;
  onUpdate: (indexSet: IndexSet) => Promise<void> | void;
  retentionStrategies: Strategies;
  retentionStrategiesContext: RetentionStrategyContext;
  rotationStrategies: Strategies;
  submitButtonText: string;
  submitLoadingText?: string;
  titleInputRef?: React.Ref<Input>;
};

type Unit = 'seconds' | 'minutes';

const toUnit = (unit: string): Unit => (unit.toLowerCase() === 'minutes' ? 'minutes' : 'seconds');

type RetentionConfigSegment = 'data_tiering' | 'legacy';

const FlexWrapper = styled.div(
  ({ theme }) => css`
    display: flex;
    flex-direction: column;
    gap: ${theme.spacings.md};
  `,
);

const SubmitWrapper = styled.div`
  display: flex;
  justify-content: flex-end;
`;

export const transformTitleToPrefix = (title: string): string => {
  if (!title) return '';

  return deburr(title) // Replace extended letters with basic Latin letters
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9_+-]+/g, '-') // Replace invalid chars with hyphen
    .replace(/^[_+-]+/, '') // Remove leading invalid chars
    .replace(/-+$/, '') // Remove trailing hyphens
    .replace(/-{2,}/g, '-'); // Collapse multiple hyphens
};

const IndexSetConfigurationForm = ({
  indexSet: initialIndexSet = undefined,
  rotationStrategies,
  retentionStrategies,
  retentionStrategiesContext,
  create = false,
  onUpdate,
  cancelLink,
  submitButtonText,
  submitLoadingText = undefined,
  titleInputRef = undefined,
}: Props) => {
  const history = useHistory();
  const productName = useProductName();
  const { isPermitted } = usePermissions();
  const ignoreFieldRestrictions = isPermitted('indexsets_field_restrictions:edit');

  const [fieldTypeRefreshIntervalUnit, setFieldTypeRefreshIntervalUnit] = useState<Unit>('seconds');
  const { loadingIndexSetTemplateDefaults, indexSetTemplateDefaults } = useIndexSetTemplateDefaults();
  const indexSet = useIndexSet(initialIndexSet);
  const [autoFillPrefix, setAutoFillPrefix] = useState<boolean>(true);
  const [fieldLimitErrors, setFieldLimitErrors] = useState<FieldLimitErrors>({});

  const getFieldRestrictions = useCallback(() => parseFieldRestrictions(indexSet?.field_restrictions), [indexSet]);

  const immutableFields = getFieldRestrictions().immutableFields;
  const hiddenFields = getFieldRestrictions().hiddenFields;

  const isCloud = AppConfig.isCloud();
  const enableDataTieringCloud = useFeature('data_tiering_cloud');

  const initialSegment = (): RetentionConfigSegment => {
    if (hiddenFields.includes('data_tiering')) return 'legacy';
    if (hiddenFields.includes('legacy')) return 'data_tiering';

    if (indexSet?.use_legacy_rotation) return 'legacy';

    return 'data_tiering';
  };

  const [selectedRetentionSegment, setSelectedRetentionSegment] = useState<RetentionConfigSegment>(initialSegment());

  const isDataTieringImmutable = useMemo(() => immutableFields.includes('data_tiering'), [immutableFields]);
  const isDataTieringLocked = isDataTieringImmutable && !ignoreFieldRestrictions;

  const prepareRetentionConfigBeforeSubmit = useCallback(
    (values: IndexSetFormValues): IndexSet => {
      const indexSetValues = { ...values };

      if (!create) {
        delete indexSetValues.index_prefix;
        delete indexSetValues.index_analyzer;
        delete indexSetValues.creation_date;
        delete indexSetValues.can_be_default;
        delete indexSetValues.default;
      }

      const legacyConfig = {
        ...indexSetValues,
        data_tiering: indexSetTemplateDefaults.data_tiering,
        use_legacy_rotation: true,
      };

      if (isCloud && !enableDataTieringCloud) {
        return legacyConfig;
      }

      if (selectedRetentionSegment === 'legacy') {
        return legacyConfig;
      }

      const configWithDataTiering = {
        ...indexSetValues,
        data_tiering: prepareDataTieringConfig(values.data_tiering, PluginStore, isDataTieringLocked),
      };

      if (loadingIndexSetTemplateDefaults || !indexSetTemplateDefaults)
        return { ...configWithDataTiering, use_legacy_rotation: false };

      const legacyindexSetTemplateDefaults = {
        rotation_strategy_class: indexSetTemplateDefaults.rotation_strategy_class,
        rotation_strategy: indexSetTemplateDefaults.rotation_strategy as RotationStrategyConfig,
        retention_strategy_class: indexSetTemplateDefaults.retention_strategy_class,
        retention_strategy: indexSetTemplateDefaults.retention_strategy as RetentionStrategyConfig,
      };

      return { ...configWithDataTiering, ...legacyindexSetTemplateDefaults, use_legacy_rotation: false };
    },
    [
      create,
      loadingIndexSetTemplateDefaults,
      indexSetTemplateDefaults,
      selectedRetentionSegment,
      enableDataTieringCloud,
      isCloud,
      isDataTieringLocked,
    ],
  );

  const [confirmation, setConfirmation] = useState<{ title: string; message: string; values: IndexSet } | null>(null);
  const [savingConfirmed, setSavingConfirmed] = useState(false);

  const dataTieringPlugin = PluginStore.exports('dataTiering').find((plugin) => plugin.type === 'hot_warm');
  const useSubmitConfirmation = dataTieringPlugin?.useIndexSetSubmitConfirmation ?? (() => () => null);
  const submitConfirmation = useSubmitConfirmation({ enabled: !create });

  const onFieldTypeRefreshIntervalChange = (
    intervalValue: number,
    unit: Unit,
    name: string,
    onChange: (name: string, value: number) => void,
    setFieldValue: (key: string, value: number) => void,
  ) => {
    onChange(name, moment.duration(intervalValue, unit).asMilliseconds());
    setFieldValue(name, moment.duration(intervalValue, unit).asMilliseconds());
    setFieldTypeRefreshIntervalUnit(unit);
  };

  const handleTitleChange = useCallback(
    (event: React.BaseSyntheticEvent, setFieldValue: (field: string, value: any) => void) => {
      if (!create || !autoFillPrefix) return;

      const transformedPrefix = transformTitleToPrefix(event.target.value);
      setFieldValue('index_prefix', transformedPrefix);
    },
    [create, autoFillPrefix],
  );

  const handlePrefixChange = useCallback(() => {
    setAutoFillPrefix(false);
  }, []);

  const detailsSectionRenderable = (): boolean => {
    if (create) return true;

    const detailsFieldsEdit = [
      'shards',
      'replicas',
      'index_optimization_max_num_segments',
      'index_optimization_disabled',
      'field_type_refresh_interval',
    ];

    return detailsFieldsEdit.filter((fieldName: string) => !hiddenFields.includes(fieldName)).length > 0;
  };

  if (!indexSet) return null;

  const onCancel = () => history.push(cancelLink);

  if (loadingIndexSetTemplateDefaults) return <Spinner />;

  const prepareInitialValues = () => {
    if (indexSet.data_tiering) {
      return {
        ...indexSet,
        data_tiering: prepareDataTieringInitialValues(indexSet.data_tiering, PluginStore, isDataTieringLocked),
      };
    }

    return indexSet as unknown as IndexSetFormValues;
  };

  const submitIndexSet = (values: IndexSet) => {
    setFieldLimitErrors({});

    return Promise.resolve(onUpdate(values)).catch((error) => {
      const errors = extractFieldLimitErrors(error);

      if (isEmpty(errors)) {
        throw error;
      }

      setFieldLimitErrors(errors);
    });
  };

  const saveConfiguration = (values: IndexSetFormValues, { setSubmitting }: FormikHelpers<IndexSetFormValues>) => {
    const preparedValues = prepareFieldLimitValues(
      prepareRetentionConfigBeforeSubmit(values),
      isFieldLimitAllowed(indexSet.index_template_type),
    );

    const required = submitConfirmation(prepareInitialValues(), preparedValues);

    if (required) {
      setConfirmation({ ...required, values: preparedValues });
      setSubmitting(false);

      return undefined;
    }

    return submitIndexSet(preparedValues);
  };

  const cancelConfirmation = () => setConfirmation(null);

  const acceptConfirmation = () => {
    const { values } = confirmation;
    cancelConfirmation();
    setSavingConfirmed(true);

    return Promise.resolve()
      .then(() => submitIndexSet(values))
      .finally(() => setSavingConfirmed(false));
  };

  return (
    <Row>
      <Col md={12}>
        {confirmation && (
          <ConfirmDialog
            show
            title={confirmation.title}
            btnConfirmText="Save"
            onCancel={cancelConfirmation}
            onConfirm={acceptConfirmation}>
            {confirmation.message}
          </ConfirmDialog>
        )}
        <Formik validateOnMount onSubmit={saveConfiguration} enableReinitialize initialValues={prepareInitialValues()}>
          {({ isValid, setFieldValue, isSubmitting, values }) => (
            <IndexRetentionProvider>
              <Form>
                <FlexWrapper>
                  <Section title="Configuration Information">
                    <FormikInput
                      type="text"
                      label="Title"
                      id="title"
                      name="title"
                      autoFocus
                      inputRef={titleInputRef}
                      help="Descriptive name of the index set."
                      onChange={(event) => handleTitleChange(event, setFieldValue)}
                      required
                    />
                    <FormikInput
                      type="text"
                      id="description"
                      label="Description"
                      name="description"
                      help="Add a description of this index set."
                      required
                    />
                  </Section>
                  {detailsSectionRenderable() && (
                    <Section title="Details">
                      {create && (
                        <IndexSetReadOnlyConfiguration
                          hiddenFields={hiddenFields}
                          immutableFields={immutableFields}
                          ignoreFieldRestrictions={ignoreFieldRestrictions}
                          onPrefixChange={handlePrefixChange}
                        />
                      )}
                      <HideOnCloud>
                        <HiddenFieldWrapper
                          hiddenFields={hiddenFields}
                          ignoreFieldRestrictions={ignoreFieldRestrictions}>
                          <FormikInput
                            type="number"
                            id="shards"
                            label="Index Shards"
                            name="shards"
                            help="Number of search cluster Shards used per index in this Index Set. Increasing the Index Shards improves the search cluster write speed of data stored to this Index Set by distributing the active write Index over multiple search nodes. Increasing the Index Shards can degrade search performance and increases the memory footprint of the Index. This value should not be set higher than the number of search nodes."
                            required
                            disabled={immutableFields?.includes('shards') && !ignoreFieldRestrictions}
                          />
                          <FormikInput
                            type="number"
                            id="replicas"
                            label="Index Replica"
                            name="replicas"
                            help="Number of search cluster Replica Shards used per Index in this Index Set. Adding Replica Shards improves search performance during parallel reads of the index, such as occurs on dashboards, and is a component of HA and backup strategy. Each Replica Shard set multiplies the storage requirement and memory footprint of the index. This value should not be set higher than the number of search nodes, and typically not higher than 1.                                   "
                            required
                            disabled={immutableFields?.includes('replicas') && !ignoreFieldRestrictions}
                          />
                          <FormikInput
                            type="number"
                            id="max-number-segments"
                            label="Maximum Number of Segments"
                            name="index_optimization_max_num_segments"
                            minLength={1}
                            help={
                              <>
                                <em>Advanced Option.</em> Maximum number of segments per Search Cluster Index after
                                optimization (force merge). Setting higher values decreases the compression ratio of
                                Index Optimization.
                              </>
                            }
                            required
                            disabled={
                              immutableFields?.includes('index_optimization_max_num_segments') &&
                              !ignoreFieldRestrictions
                            }
                          />
                          <FormikInput
                            type="checkbox"
                            id="index-optimization-disabled"
                            label="Disable Index Optimization after Rotation"
                            name="index_optimization_disabled"
                            help={
                              <>
                                <em>Advanced Option.</em> Index Optimization is a compression process that occurs after
                                an active Index has been rotated and reduces the size of an Index on disk. It manifests
                                as a CPU intensive maintenance task performed by the search cluster after Index
                                rotation. Compressing Indexes improves search performance and decreases the storage
                                footprint of Index Sets.
                              </>
                            }
                            disabled={
                              immutableFields?.includes('index_optimization_disabled') && !ignoreFieldRestrictions
                            }
                          />
                          <Field name="field_type_refresh_interval">
                            {({ field: { name, value, onChange } }) => (
                              <TimeUnitInput
                                label="Field Type Refresh Interval"
                                help={
                                  <>
                                    <em>Advanced Option.</em> How often the Field Type Information for the active write
                                    Index will be updated. Setting this value higher can marginally reduce search
                                    cluster overhead and improve performance, but will result in new data messages
                                    longer to be searchable in {productName}.
                                  </>
                                }
                                value={moment.duration(value, 'milliseconds').as(fieldTypeRefreshIntervalUnit)}
                                unit={fieldTypeRefreshIntervalUnit.toUpperCase()}
                                units={['SECONDS', 'MINUTES']}
                                update={(intervalValue: number, unit: string) =>
                                  onFieldTypeRefreshIntervalChange(
                                    intervalValue,
                                    toUnit(unit),
                                    name,
                                    onChange,
                                    setFieldValue,
                                  )
                                }
                                required
                                disabled={
                                  immutableFields?.includes('field_type_refresh_interval') && !ignoreFieldRestrictions
                                }
                              />
                            )}
                          </Field>
                        </HiddenFieldWrapper>
                      </HideOnCloud>
                    </Section>
                  )}
                  <IndexSetRotationRetentionConfigurationSection
                    values={values}
                    indexSet={indexSet}
                    retentionStrategies={retentionStrategies}
                    retentionStrategiesContext={retentionStrategiesContext}
                    rotationStrategies={rotationStrategies}
                    hiddenFields={hiddenFields}
                    immutableFields={immutableFields}
                    ignoreFieldRestrictions={ignoreFieldRestrictions}
                    isCloud={isCloud}
                    enableDataTieringCloud={enableDataTieringCloud}
                    selectedRetentionSegment={selectedRetentionSegment}
                    setSelectedRetentionSegment={setSelectedRetentionSegment}
                  />
                  {isIndexFieldTypeChangeAllowed(indexSet) && (
                    <Section title="Field Type Profile">
                      <Field name="field_type_profile">
                        {({ field: { name, value } }) => (
                          <IndexSetProfileConfiguration
                            value={value}
                            onChange={(profileId) => {
                              setFieldValue(name, profileId);
                            }}
                            name={name}
                          />
                        )}
                      </Field>
                    </Section>
                  )}
                  {isFieldLimitAllowed(indexSet.index_template_type) && (
                    <Section title="Field Limit">
                      <FieldLimitSettings
                        errors={fieldLimitErrors}
                        profile={{
                          id: values.field_type_profile,
                          isIlluminate: isIlluminateTemplateType(indexSet.index_template_type),
                          keptFieldsCount: indexSet.kept_fields_count,
                        }}
                      />
                    </Section>
                  )}
                  <Section title="Important Note">
                    <Alert bsStyle="info">
                      These changes do not apply to any existing indices. They only apply to newly created indices. To
                      apply this to the current index set immediately, rotate the index.
                    </Alert>
                  </Section>
                  <SubmitWrapper>
                    <FormSubmit
                      disabledSubmit={!isValid}
                      submitButtonText={submitButtonText}
                      submitLoadingText={submitLoadingText}
                      isSubmitting={isSubmitting || savingConfirmed}
                      isAsyncSubmit
                      displayCancel
                      onCancel={onCancel}
                    />
                  </SubmitWrapper>
                </FlexWrapper>
              </Form>
            </IndexRetentionProvider>
          )}
        </Formik>
      </Col>
    </Row>
  );
};

export default IndexSetConfigurationForm;
