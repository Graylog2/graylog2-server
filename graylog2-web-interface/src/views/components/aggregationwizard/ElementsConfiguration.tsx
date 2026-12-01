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
import { useFormikContext } from 'formik';
import styled from 'styled-components';

import type AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import StickyBottomActions from 'views/components/widgets/StickyBottomActions';
import SaveOrCancelButtons from 'views/components/widgets/SaveOrCancelButtons';
import EmptyStateConfigurationSection from 'views/components/widgets/EmptyStateConfigurationSection';

import ElementConfigurationSection from './ElementConfigurationSection';
import ElementsConfigurationActions from './ElementsConfigurationActions';
import type { AggregationElement } from './AggregationElementType';
import type { WidgetConfigFormValues } from './WidgetConfigForm';

const Container = styled.div`
  position: relative;
  height: 100%;
`;

// The empty state configuration is shown below the visualization configuration.
const EMPTY_STATE_AFTER_ELEMENT = 'visualization';

const _sortConfiguredElements = (
  values: WidgetConfigFormValues,
  aggregationElementsByKey: { [k: string]: AggregationElement<keyof WidgetConfigFormValues> },
) =>
  Object.keys(aggregationElementsByKey)
    .map(
      (elementKey: keyof WidgetConfigFormValues) =>
        [elementKey, values[aggregationElementsByKey[elementKey].key]] as [
          keyof WidgetConfigFormValues,
          WidgetConfigFormValues[keyof WidgetConfigFormValues],
        ],
    )
    .sort(
      ([elementKey1], [elementKey2]) =>
        aggregationElementsByKey[elementKey1].order - aggregationElementsByKey[elementKey2].order,
    );

type Props = {
  aggregationElementsByKey: { [k: string]: AggregationElement<keyof WidgetConfigFormValues> };
  config: AggregationWidgetConfig;
  onConfigChange: (config: AggregationWidgetConfig) => void;
  onCreate: (
    elementKey: string,
    values: WidgetConfigFormValues,
    setValues: (formValues: WidgetConfigFormValues) => void,
  ) => void;
  onCancel: () => void;
};

const ElementsConfiguration = ({ aggregationElementsByKey, config, onConfigChange, onCreate, onCancel }: Props) => {
  const { values, setValues } = useFormikContext<WidgetConfigFormValues>();
  const sortedElements = _sortConfiguredElements(values, aggregationElementsByKey);

  return (
    <Container>
      <StickyBottomActions
        actions={
          <>
            <ElementsConfigurationActions />
            <SaveOrCancelButtons onCancel={onCancel} />
          </>
        }>
        <div>
          {sortedElements.map(([elementKey, elementFormValues]) => {
            const aggregationElement = aggregationElementsByKey[elementKey];

            if (!aggregationElement) {
              throw new Error(`Aggregation element with key ${elementKey} is missing but configured for this widget.`);
            }

            const { component: ConfigurationSection, isEmpty } = aggregationElement;
            const empty = isEmpty(elementFormValues);

            if (!ConfigurationSection) return null;

            return (
              <React.Fragment key={aggregationElement.key}>
                <ElementConfigurationSection
                  allowCreate={aggregationElement.allowCreate(values)}
                  isEmpty={empty}
                  onCreate={() => onCreate(aggregationElement.key, values, setValues)}
                  elementTitle={aggregationElement.title}
                  sectionTitle={aggregationElement.sectionTitle}>
                  <ConfigurationSection config={config} onConfigChange={onConfigChange} />
                </ElementConfigurationSection>
                {aggregationElement.key === EMPTY_STATE_AFTER_ELEMENT && <EmptyStateConfigurationSection />}
              </React.Fragment>
            );
          })}
        </div>
      </StickyBottomActions>
    </Container>
  );
};

export default ElementsConfiguration;
