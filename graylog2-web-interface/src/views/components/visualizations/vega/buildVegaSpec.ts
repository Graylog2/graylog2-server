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
import omit from 'lodash/omit';
import isPlainObject from 'lodash/isPlainObject';
import type { Spec } from 'vega';

import type { VegaRecord } from './toVegaRecords';

export const VEGA_DATA_NAME = 'aggregation';

type ParseResult = { spec: Spec; error?: undefined } | { spec?: undefined; error: string };

export const parseVegaSpec = (spec: string): ParseResult => {
  try {
    const parsed = JSON.parse(spec);

    return isPlainObject(parsed) ? { spec: parsed } : { error: 'The Vega specification must be a JSON object.' };
  } catch (e) {
    return { error: `The Vega specification is no valid JSON: ${e instanceof Error ? e.message : e}` };
  }
};

const withAggregationData = (data: Spec['data'], values: Array<VegaRecord>): Spec['data'] => {
  const userData = Array.isArray(data) ? data : [];

  if (!userData.some(({ name }) => name === VEGA_DATA_NAME)) {
    return [{ name: VEGA_DATA_NAME, values }, ...userData];
  }

  return userData.map((entry) =>
    entry.name === VEGA_DATA_NAME ? { ...omit(entry, ['url', 'source']), values } : entry,
  ) as Spec['data'];
};

const buildVegaSpec = (spec: Spec, values: Array<VegaRecord>, width: number, height: number): Spec => ({
  autosize: { type: 'fit', contains: 'padding' },
  ...spec,
  width,
  height,
  data: withAggregationData(spec.data, values),
});

export default buildVegaSpec;
