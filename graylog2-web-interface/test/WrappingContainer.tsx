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
import React from 'react';
import { MemoryRouter } from 'react-router-dom';

import DefaultQueryParamProvider from 'routing/DefaultQueryParamProvider';
import MetricsContext from 'contexts/MetricsContext';

import DefaultQueryClientProvider from './DefaultQueryClientProvider';
import DefaultProviders from './DefaultProviders';
import { routerTestProps } from './routerTestProps';

type Props = {
  children: React.ReactNode;
  initialEntries?: Array<string>;
};

const noopMetricsContext = {
  metrics: {},
  isLoading: false,
  isComplete: true,
  isError: false,
  fetchedNames: [],
  subscribe: () => {},
  unsubscribe: () => {},
};

const WrappingContainer = ({ children, initialEntries = undefined }: Props) => (
  <DefaultQueryClientProvider>
    <MetricsContext.Provider value={noopMetricsContext}>
      <MemoryRouter initialEntries={initialEntries} {...routerTestProps}>
        <DefaultQueryParamProvider>
          <DefaultProviders env="test">{children}</DefaultProviders>
        </DefaultQueryParamProvider>
      </MemoryRouter>
    </MetricsContext.Provider>
  </DefaultQueryClientProvider>
);

export default WrappingContainer;
