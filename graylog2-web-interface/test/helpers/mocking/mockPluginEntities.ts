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
import type { PluginExports } from 'graylog-web-plugin/plugin';

import usePluginEntities from 'hooks/usePluginEntities';

import asMock from './AsMock';

type PluginEntities = { [K in keyof PluginExports]?: ReturnType<typeof usePluginEntities<K>> };

let mockedEntities: PluginEntities = {};

afterEach(() => {
  mockedEntities = {};
});

// Merges with the entities mocked earlier in the same test.
const mockPluginEntities = (entities: PluginEntities) => {
  mockedEntities = { ...mockedEntities, ...entities };
  const currentEntities = mockedEntities;

  asMock(usePluginEntities).mockImplementation((key) => currentEntities[key]);
};

export default mockPluginEntities;
