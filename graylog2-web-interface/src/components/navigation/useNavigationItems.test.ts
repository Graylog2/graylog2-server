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

import { asMock } from 'helpers/mocking';
import usePluginEntities from 'hooks/usePluginEntities';

import useNavigationItems from './useNavigationItems';

jest.mock('hooks/usePluginEntities');
jest.mock('hooks/usePermissions', () => () => ({ isPermitted: () => true }));

describe('useNavigationItems', () => {
  it('calls `useCondition` of security menu item on every render, when license is invalid', () => {
    const useCondition = jest.fn(() => false);
    const navigation = [{ description: 'Security', children: [], useCondition }];
    asMock(usePluginEntities).mockImplementation((key) => (key === 'navigation' ? navigation : []) as any);

    const { rerender } = renderHook(() => useNavigationItems());
    const callsAfterFirstRender = useCondition.mock.calls.length;

    rerender();

    expect(callsAfterFirstRender).toBeGreaterThan(0);
    expect(useCondition.mock.calls.length).toBeGreaterThan(callsAfterFirstRender);
  });
});
