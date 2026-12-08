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
import { mockPluginEntities } from 'helpers/mocking';
import usePluginEntities from 'hooks/usePluginEntities';

jest.mock('hooks/usePluginEntities');

const globalProvider = () => null;
const messageTableProvider = () => null;

describe('mockPluginEntities', () => {
  it('merges entities of multiple calls', () => {
    mockPluginEntities({ globalContextProviders: [globalProvider] });
    mockPluginEntities({ 'views.components.widgets.messageTable.contextProviders': [messageTableProvider] });

    expect(usePluginEntities('globalContextProviders')).toEqual([globalProvider]);
    expect(usePluginEntities('views.components.widgets.messageTable.contextProviders')).toEqual([messageTableProvider]);
  });

  it('overrides entities of the same key', () => {
    mockPluginEntities({ globalContextProviders: [globalProvider] });
    mockPluginEntities({ globalContextProviders: [] });

    expect(usePluginEntities('globalContextProviders')).toEqual([]);
  });

  it('does not merge with entities of previous tests', () => {
    mockPluginEntities({ globalContextProviders: [globalProvider] });

    expect(usePluginEntities('globalContextProviders')).toEqual([globalProvider]);
    expect(usePluginEntities('views.components.widgets.messageTable.contextProviders')).toBeUndefined();
  });
});
