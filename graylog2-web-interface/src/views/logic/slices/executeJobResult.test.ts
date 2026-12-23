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
import * as Immutable from 'immutable';

import { asMock } from 'helpers/mocking';
import fetch from 'logic/rest/FetchProvider';
import { getBrowserTimezone } from 'util/DateTime';
import Search from 'views/logic/search/Search';
import SearchExecutionState from 'views/logic/search/SearchExecutionState';
import ParameterBinding from 'views/logic/parameters/ParameterBinding';

import { startJob } from './executeJobResult';

jest.mock('logic/rest/FetchProvider', () => jest.fn());
jest.mock('util/DateTime', () => ({
  ...jest.requireActual('util/DateTime'),
  getBrowserTimezone: jest.fn(),
}));

describe('executeJobResult', () => {
  it('submits the browser time zone when starting a search job', async () => {
    asMock(getBrowserTimezone).mockReturnValue('Europe/Berlin');
    asMock(fetch).mockResolvedValue({ id: 'job-id', executing_node: 'node-id' });

    const executionState = SearchExecutionState.create(Immutable.Map({ foo: ParameterBinding.forValue('bar') }));

    await startJob(Search.create(), ['search-type-id'], executionState, ['query-id']);

    const [method, , body] = asMock(fetch).mock.calls[0];

    expect(method).toBe('POST');
    expect(JSON.parse(body)).toMatchObject({
      timezone: 'Europe/Berlin',
      global_override: { keep_queries: ['query-id'], keep_search_types: ['search-type-id'] },
      parameter_bindings: { foo: { type: 'value', value: 'bar' } },
    });
  });
});
