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
import { renderHook } from 'wrappedTestingLibrary/hooks';

import MockStore from 'helpers/mocking/StoreMock';

import useWelcomePageConfig from './useWelcomePageConfig';

const mockConfig = { disable_metrics: true, empty_states: { 'Messages Today': 'Nothing', 'Top 5 Sources': 'Nope' } };

const mockList = jest.fn().mockResolvedValue(undefined);
const mockUpdate = jest.fn().mockResolvedValue(undefined);

jest.mock('stores/configurations/ConfigurationsStore', () => ({
  ConfigurationsStore: MockStore([
    'getInitialState',
    () => ({ configuration: { 'org.graylog2.configuration.WelcomePageConfiguration': mockConfig } }),
  ]),
  ConfigurationsActions: {
    list: (...args: unknown[]) => mockList(...args),
    update: (...args: unknown[]) => mockUpdate(...args),
  },
}));

describe('useWelcomePageConfig empty states', () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  it('provides the configured empty states', () => {
    const { result } = renderHook(() => useWelcomePageConfig());

    expect(result.current.emptyStates).toEqual(mockConfig.empty_states);
  });

  it('stores a text and keeps the other settings and texts', async () => {
    const { result } = renderHook(() => useWelcomePageConfig());

    await result.current.setEmptyState('Messages Today', 'New text');

    expect(mockUpdate).toHaveBeenCalledWith('org.graylog2.configuration.WelcomePageConfiguration', {
      disable_metrics: true,
      empty_states: { 'Messages Today': 'New text', 'Top 5 Sources': 'Nope' },
    });
  });

  it('removes the text of a widget when it is blank', async () => {
    const { result } = renderHook(() => useWelcomePageConfig());

    await result.current.setEmptyState('Messages Today', undefined);

    expect(mockUpdate).toHaveBeenCalledWith('org.graylog2.configuration.WelcomePageConfiguration', {
      disable_metrics: true,
      empty_states: { 'Top 5 Sources': 'Nope' },
    });
  });
});
