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
import uniq from 'lodash/uniq';

import {
  escape,
  addToQuery,
  predicate,
  not,
  concatQueryStrings,
  edgeClause,
  formatValueForQuery,
} from 'views/logic/queries/QueryHelper';
import recordQueryStringUsage from 'views/logic/queries/recordQueryStringUsage';
import type FieldType from 'views/logic/fieldtypes/FieldType';
import type { ViewsDispatch } from 'views/stores/useViewsDispatch';
import type { RootState } from 'views/types';
import { updateQueryString } from 'views/logic/slices/viewSlice';
import { selectQueryString } from 'views/logic/slices/viewSelectors';
import hasMultipleValueForActions from 'views/components/visualizations/utils/hasMultipleValueForActions';
import type { ValuePath } from 'views/logic/valueactions/ValueActionHandler';
import type Widget from 'views/logic/widgets/Widget';
import { fieldValueOrClause } from 'views/logic/valueactions/ValueActionQueryHelper';
import type { QueryValue, QueryValueForClause } from 'views/logic/valueactions/ValueActionQueryHelper';

type ValueArgument = QueryValue | Array<QueryValue>;
type ValueToExclude = { field: string; value?: ValueArgument; type?: FieldType };
type ArrayValueToExclude = QueryValueForClause & { field: string };

const formatNewQuery = (oldQuery: string, field: string, value: any, type?: FieldType) =>
  addToQuery(oldQuery, not(predicate(field, formatValueForQuery(value, type, field))));

const valuesFromArray = (field: string, value: Array<QueryValue>, type?: FieldType): Array<ArrayValueToExclude> =>
  value.map((arrayValue) => ({ field, value: arrayValue, type }));

// Negates a single OR group of all value path entries, e.g. `NOT (source:a OR target:a)` — exclude
// every message where the value appears in any of the configured groupings.
const excludeOrClause = (oldQuery: string, valuePath: ValuePath) => {
  const orGroup = concatQueryStrings(
    valuePath.map((path) => {
      const [pathField, pathValue] = Object.entries(path)[0];

      return predicate(pathField, escape(pathValue));
    }),
    { operator: 'OR', withBrackets: false },
  );

  return addToQuery(oldQuery, not(`(${orGroup})`));
};

// Negates the symmetric edge clause, e.g. `NOT ((source:a AND target:b) OR (source:b AND target:a))`.
const excludeEdgeClause = (oldQuery: string, valuePath: ValuePath) => {
  const [e0, e1] = valuePath;
  const [f0, v0] = Object.entries(e0)[0];
  const [f1, v1] = Object.entries(e1)[0];

  return addToQuery(oldQuery, not(edgeClause({ field: f0, value: v0 }, { field: f1, value: v1 })));
};

type QueryArgs = {
  field: string;
  value?: ValueArgument;
  type?: FieldType;
  contexts?: { valuePath?: ValuePath; valuePathOperator?: 'AND' | 'OR' | 'EDGE'; widget?: Widget } | null;
};

type Args = QueryArgs & {
  queryId: string;
};

// Also used outside of views, e.g. for widgets which keep their own query.
export const excludeValueFromQuery = (oldQuery: string, { field, value, type, contexts }: QueryArgs) => {
  const multipleValues = hasMultipleValueForActions(contexts);
  const fieldValueIsArray = Array.isArray(value);
  const arrayValuesToExclude = fieldValueIsArray ? valuesFromArray(field, value, type) : [];

  const getValues = (): Array<ValueToExclude> => {
    if (multipleValues) return contexts.valuePath.map(() => ({ field, value, type }));
    if (fieldValueIsArray) return arrayValuesToExclude;

    return [{ field, value, type }];
  };

  const valuesToAdd = uniq(getValues());

  let newQuery: string;

  const shouldExcludeArrayFieldValuesWithOr = !multipleValues && arrayValuesToExclude.length > 1;

  if (multipleValues && contexts?.valuePathOperator === 'EDGE') {
    newQuery = excludeEdgeClause(oldQuery, contexts.valuePath);
  } else if (multipleValues && contexts?.valuePathOperator === 'OR') {
    newQuery = excludeOrClause(oldQuery, contexts.valuePath);
  } else if (shouldExcludeArrayFieldValuesWithOr) {
    newQuery = addToQuery(oldQuery, not(fieldValueOrClause(field, arrayValuesToExclude)));
  } else {
    newQuery = valuesToAdd.reduce(
      (prev, valueToAdd) => formatNewQuery(prev, valueToAdd.field, valueToAdd.value, valueToAdd.type),
      oldQuery,
    );
  }

  return newQuery;
};

const ExcludeFromQueryHandler =
  ({ queryId, ...args }: Args) =>
  async (dispatch: ViewsDispatch, getState: () => RootState) => {
    const oldQuery = selectQueryString(queryId)(getState());
    const newQuery = excludeValueFromQuery(oldQuery, args);

    await recordQueryStringUsage(newQuery, oldQuery);

    return dispatch(updateQueryString(queryId, newQuery));
  };

export default ExcludeFromQueryHandler;
