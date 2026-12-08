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
import { useCallback, useMemo } from 'react';
import { Field, useFormikContext } from 'formik';
import styled from 'styled-components';
import isFunction from 'lodash/isFunction';

import { Checkbox } from 'components/bootstrap';
import { FormField } from 'components/common';
import Select from 'components/common/Select';
import usePluginEntities from 'hooks/usePluginEntities';
import { defaultCompare } from 'logic/DefaultCompare';
import type { WidgetConfigFormValues } from 'views/components/aggregationwizard/WidgetConfigForm';
import { TIMESTAMP_FIELD } from 'views/Constants';
import { DateType } from 'views/logic/aggregationbuilder/Pivot';
import useSendTelemetry from 'logic/telemetry/useSendTelemetry';
import { TELEMETRY_EVENT_TYPE } from 'logic/telemetry/Constants';

import VisualizationConfigurationOptions from './VisualizationConfigurationOptions';
import VisualizationElement from './VisualizationElement';

import ElementConfigurationContainer from '../ElementConfigurationContainer';

const EventAnnotationCheckbox = styled(Checkbox)`
  input[type='checkbox'] {
    margin-right: 0;
    right: 0;
  }
`;

const isTimeline = (values: WidgetConfigFormValues) => {
  if (!values.groupBy?.groupings || values.groupBy.groupings.length === 0) {
    return false;
  }

  const firstRowGrouping = values.groupBy.groupings.find((grouping) => grouping.direction === 'row');

  return firstRowGrouping?.type === DateType && firstRowGrouping?.fields?.[0] === TIMESTAMP_FIELD;
};

const VisualizationConfiguration = () => {
  const visualizationTypes = usePluginEntities('visualizationTypes');
  const findVisualizationType = useCallback(
    (type: string) => visualizationTypes.find((visualizationType) => visualizationType.type === type),
    [visualizationTypes],
  );

  const visualizationTypeOptions = useMemo(
    () =>
      visualizationTypes
        .sort((v1, v2) => defaultCompare(v1.displayName, v2.displayName))
        .map(({ displayName, type }) => ({ label: displayName, value: type })),
    [visualizationTypes],
  );

  const { values, setFieldValue } = useFormikContext<WidgetConfigFormValues>();
  const currentVisualizationType = findVisualizationType(values.visualization.type);
  const sendTelemetry = useSendTelemetry();

  const setNewVisualizationType = useCallback(
    (newValue: string) => {
      const type = findVisualizationType(newValue);
      const createConfig = type.config?.createConfig ?? (() => ({}));

      sendTelemetry(TELEMETRY_EVENT_TYPE.SEARCH_WIDGET_ACTION.VISUALIZATION_TYPE_SELECTED, {
        app_section: 'search-widget',
        app_action_value: 'visualization-type-select',
        event_details: { visualizationType: newValue },
      });

      setFieldValue(
        'visualization',
        {
          type: newValue,
          config: createConfig(),
        },
        true,
      );
    },
    [findVisualizationType, sendTelemetry, setFieldValue],
  );

  const isTimelineChart = isTimeline(values);
  const supportsEventAnnotations = currentVisualizationType.capabilities?.includes('event-annotations') ?? false;

  const configurationOptionFields = useMemo(() => {
    const fields = currentVisualizationType.config?.fields;
    if (!isFunction(fields)) return fields ?? [];

    return fields({ formValues: values });
  }, [currentVisualizationType.config?.fields, values]);

  return (
    <ElementConfigurationContainer elementTitle={VisualizationElement.title}>
      <Field name="visualization.type">
        {({ field: { name, value }, meta: { error } }) => (
          <FormField
            id="visualization-type-select"
            label="Type"
            error={error}
            labelClassName="col-sm-3"
            wrapperClassName="col-sm-9">
            <Select
              options={visualizationTypeOptions}
              aria-label="Select visualization type"
              clearable={false}
              name={name}
              value={value}
              onChange={(newValue: string) => {
                if (newValue !== value) {
                  setNewVisualizationType(newValue);
                }
              }}
              size="small"
            />
          </FormField>
        )}
      </Field>
      {isTimelineChart && supportsEventAnnotations && (
        <Field name="visualization.eventAnnotation">
          {({ field: { name, value = false }, meta: { error } }) => (
            <FormField
              id={`${name}-input`}
              label="Show Event annotations"
              error={error}
              labelClassName="col-sm-11"
              wrapperClassName="col-sm-1">
              <EventAnnotationCheckbox
                id={`${name}-input`}
                name={name}
                onChange={() => setFieldValue(name, !value)}
                checked={value}
                className="pull-right"
              />
            </FormField>
          )}
        </Field>
      )}
      <VisualizationConfigurationOptions name="visualization.config" fields={configurationOptionFields} />
    </ElementConfigurationContainer>
  );
};

export default VisualizationConfiguration;
