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
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { renderHook } from 'wrappedTestingLibrary/hooks';
import { render, screen, waitFor } from 'wrappedTestingLibrary';

describe('DefaultQueryClientProvider', () => {
  it('supports query keys containing BigInt values', async () => {
    const queryFn = jest.fn(async () => 'result');

    const { result } = renderHook(() =>
      useQuery({ queryKey: ['message', { big_number: BigInt('9223372036854775807') }], queryFn }),
    );

    await waitFor(() => expect(result.current.data).toBe('result'));

    expect(queryFn).toHaveBeenCalledTimes(1);
  });

  it('shares cached data with components mounted after a rerender', async () => {
    const queryFn = jest.fn(async () => 'result');
    const Data = () => {
      const { data } = useQuery({ queryKey: ['cached'], queryFn, staleTime: Infinity });

      return <span>{data}</span>;
    };

    const { rerender } = render(<Data />);
    await screen.findByText('result');

    rerender(
      <>
        <Data />
        <Data />
      </>,
    );

    await waitFor(() => expect(screen.getAllByText('result')).toHaveLength(2));
    expect(queryFn).toHaveBeenCalledTimes(1);
  });

  it('does not keep the options of an earlier test render', () => {
    renderHook(() => useQueryClient(), {
      queryClientOptions: { defaultOptions: { queries: { retry: 3 } } },
    });

    const { result } = renderHook(() => useQueryClient());

    expect(result.current.getDefaultOptions().queries?.retry).toBe(false);
  });
});
