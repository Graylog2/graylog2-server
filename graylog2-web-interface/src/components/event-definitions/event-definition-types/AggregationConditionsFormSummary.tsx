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
import styled from 'styled-components';

import { Button } from 'components/bootstrap';
import { Icon, Section } from 'components/common';

import AggregationConditionSummary from './AggregationConditionSummary';

const StyledButton = styled(Button)`
  margin-left: 15px;
  vertical-align: baseline;
`;

type AggregationConditionsFormSummaryProps = {
  conditions: any;
  series: any[];
  expressionValidation?: any;
  showInlineValidation?: boolean;
  toggleShowValidation: (...args: any[]) => void;
};

const AggregationConditionsFormSummary = ({
  conditions,
  series,
  expressionValidation = { isValid: true },
  showInlineValidation = false,
  toggleShowValidation,
}: AggregationConditionsFormSummaryProps) => (
  <div>
    <Section title="Condition summary" titleAs="h3">
      {expressionValidation.isValid ? (
        <p className="text-success">
          <Icon size="md" name="check_box" />
          &nbsp;Condition is valid
        </p>
      ) : (
        <p className="text-danger">
          <Icon size="md" name="warning" />
          &nbsp;Condition is not valid
          <StyledButton bsSize="xsmall" onClick={toggleShowValidation}>
            {showInlineValidation ? 'Hide errors' : 'Show errors'}
          </StyledButton>
        </p>
      )}
      <b>Preview:</b> <AggregationConditionSummary series={series} conditions={conditions} />
    </Section>
  </div>
);

export default AggregationConditionsFormSummary;
