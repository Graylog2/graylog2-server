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
import { render, screen } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import asMock from 'helpers/mocking/AsMock';
import usePermissions from 'hooks/usePermissions';

import DebugMetricsBanner from './DebugMetricsBanner';
import useDebugMetricsConfig from './useDebugMetricsConfig';

jest.mock('./useDebugMetricsConfig');
jest.mock('hooks/usePermissions');

const permitOnly = (granted: Array<string>) => {
  const permitted = (permissions: string | Array<string>) => [permissions].flat().every((p) => granted.includes(p));
  asMock(usePermissions).mockReturnValue({ isPermitted: permitted, isAnyPermitted: permitted, isAdmin: false });
};

const mockConfig = (overrides: Partial<ReturnType<typeof useDebugMetricsConfig>> = {}) => {
  const config = {
    metricsEnabled: true,
    isLoading: false,
    refresh: jest.fn(),
    disable: jest.fn(),
    ...overrides,
  };
  asMock(useDebugMetricsConfig).mockReturnValue(config);

  return config;
};

describe('DebugMetricsBanner', () => {
  beforeEach(() => {
    permitOnly(['pipeline_rule:edit']);
  });

  it('renders nothing when debug metrics are disabled', () => {
    mockConfig({ metricsEnabled: false });
    render(<DebugMetricsBanner />);

    expect(screen.queryByText(/debug metrics are enabled/i)).not.toBeInTheDocument();
  });

  it('disables debug metrics with the pipeline_rule:edit permission', async () => {
    const config = mockConfig();
    render(<DebugMetricsBanner />);

    await userEvent.click(screen.getByRole('button', { name: /disable debug metrics/i }));

    expect(config.disable).toHaveBeenCalled();
  });

  it('hides the disable button with only the pipeline:edit permission', () => {
    permitOnly(['pipeline:edit']);
    mockConfig();
    render(<DebugMetricsBanner />);

    expect(screen.getByText(/debug metrics are enabled/i)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /disable debug metrics/i })).not.toBeInTheDocument();
  });
});
