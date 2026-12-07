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
import { act, renderHook, waitFor } from 'wrappedTestingLibrary/hooks';

import { asMock } from 'helpers/mocking';
import { fetchPeriodically } from 'logic/rest/FetchProvider';
import { useMetrics } from 'hooks/useMetrics';

import MetricsProvider from './MetricsProvider';

jest.mock('logic/rest/FetchProvider', () => ({ fetchPeriodically: jest.fn() }));

const metric = (fullName: string) => ({
  full_name: fullName,
  name: fullName,
  type: 'counter',
  metric: { count: 1 },
});

const renderUseMetrics = (initialNames = ['org.graylog2.example']) =>
  renderHook(({ names }) => useMetrics(names), {
    initialProps: { names: initialNames },
    wrapper: ({ children }: React.PropsWithChildren) => <MetricsProvider>{children}</MetricsProvider>,
  });

describe('MetricsProvider', () => {
  it('reports complete metrics when every node responded', async () => {
    asMock(fetchPeriodically).mockResolvedValue({ 'node-a': { metrics: [metric('org.graylog2.example')] } });

    const { result } = renderUseMetrics();

    await waitFor(() => expect(result.current.data['node-a']).toBeDefined());

    expect(result.current.isComplete).toBe(true);
  });

  it('reports incomplete metrics when a node did not respond', async () => {
    asMock(fetchPeriodically).mockResolvedValue({
      'node-a': { metrics: [metric('org.graylog2.example')] },
      'node-b': null,
    });

    const { result } = renderUseMetrics();

    await waitFor(() => expect(result.current.data['node-a']).toBeDefined());

    expect(result.current.isComplete).toBe(false);
  });

  it('reports metrics as not current until they were fetched for the requested names', async () => {
    asMock(fetchPeriodically).mockResolvedValue({ 'node-a': { metrics: [metric('org.graylog2.first')] } });

    const { result, rerender } = renderUseMetrics(['org.graylog2.first']);

    await waitFor(() => expect(result.current.isCurrent).toBe(true));

    let resolveSecond: (response: unknown) => void;
    asMock(fetchPeriodically).mockReturnValue(
      new Promise((resolve) => {
        resolveSecond = resolve;
      }),
    );

    rerender({ names: ['org.graylog2.second'] });

    await waitFor(() =>
      expect(fetchPeriodically).toHaveBeenLastCalledWith('POST', expect.any(String), {
        metrics: ['org.graylog2.second'],
      }),
    );

    expect(result.current.isCurrent).toBe(false);

    await act(async () => resolveSecond({ 'node-a': { metrics: [metric('org.graylog2.second')] } }));

    await waitFor(() => expect(result.current.isCurrent).toBe(true));
  });

  it('does not report newly requested metrics as incomplete because of the previous response', async () => {
    asMock(fetchPeriodically).mockResolvedValue({
      'node-a': { metrics: [metric('org.graylog2.first')] },
      'node-b': null,
    });

    const { result, rerender } = renderUseMetrics(['org.graylog2.first']);

    await waitFor(() => expect(result.current.isCurrent).toBe(true));

    expect(result.current.isComplete).toBe(false);

    asMock(fetchPeriodically).mockReturnValue(new Promise(() => {}));

    rerender({ names: ['org.graylog2.second'] });

    expect(result.current.isCurrent).toBe(false);
    expect(result.current.isComplete).toBe(true);
  });
});
