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
import union from 'lodash/union';

import type { EventDefinitionSeries } from 'components/event-definitions/event-definitions-types';

export type Expression = {
  expr: string;
  value?: number;
  ref?: string;
  left?: Expression;
  right?: Expression;
  child?: Expression;
};

type ValidationNode = {
  message?: string;
  left?: ValidationNode;
  right?: ValidationNode;
  child?: ValidationNode;
};

type ValidationResult = {
  isValid: boolean;
  validationTree?: ValidationNode;
  errors?: Array<string>;
};

const flattenValidationTree = (validationTree: ValidationNode, errors: Array<string> = []): Array<string> => {
  if (validationTree.message) {
    return union(errors, [validationTree.message]);
  }

  if (validationTree.left) {
    return union(errors, flattenValidationTree(validationTree.left), flattenValidationTree(validationTree.right!));
  }

  if (validationTree.child) {
    return union(errors, flattenValidationTree(validationTree.child));
  }

  return errors;
};

const validateExpressionTree = (
  expression: Expression,
  series: Array<EventDefinitionSeries>,
  validationTree: ValidationNode = {},
): ValidationNode => {
  switch (expression.expr) {
    case 'number':
      return Number.isFinite(expression.value) ? {} : { message: 'Threshold must be a valid number' };
    case 'number-ref':
      /* eslint-disable no-case-declarations */
      const error = { message: 'Function must be set' };

      if (!expression.ref) {
        return error;
      }

      const selectedSeries = series.find((s) => s.id === expression.ref);

      if (selectedSeries?.type === 'percentage' && selectedSeries?.strategy === 'SUM' && !selectedSeries?.field) {
        return { message: 'Field must be set' };
      }

      if (
        !selectedSeries?.field &&
        (selectedSeries?.type === 'avg' ||
          selectedSeries?.type === 'card' ||
          selectedSeries?.type === 'latest' ||
          selectedSeries?.type === 'max' ||
          selectedSeries?.type === 'min' ||
          selectedSeries?.type === 'percentile' ||
          selectedSeries?.type === 'stddev' ||
          selectedSeries?.type === 'sum' ||
          selectedSeries?.type === 'sumofsquares' ||
          selectedSeries?.type === 'variance')
      ) {
        return { message: 'Field must be set' };
      }

      return selectedSeries?.type ? {} : error;
    /* eslint-enable no-case-declarations */
    case '&&':
    case '||':
    case '<':
    case '<=':
    case '>':
    case '>=':
    case '==':
      return {
        left: validateExpressionTree(expression.left!, series, validationTree),
        right: validateExpressionTree(expression.right!, series, validationTree),
      };
    case 'group':
      return { child: validateExpressionTree(expression.child!, series, validationTree) };
    default:
      return { message: 'Condition must be set' };
  }
};

const validateExpression = (
  expression: Expression | undefined | null,
  series: Array<EventDefinitionSeries>,
): ValidationResult => {
  const validationResults: ValidationResult = { isValid: false };

  if (!expression) {
    validationResults.isValid = true;

    return validationResults;
  }

  validationResults.validationTree = validateExpressionTree(expression, series);
  validationResults.errors = flattenValidationTree(validationResults.validationTree);
  validationResults.isValid = validationResults.errors.length === 0;

  return validationResults;
};

export default validateExpression;
