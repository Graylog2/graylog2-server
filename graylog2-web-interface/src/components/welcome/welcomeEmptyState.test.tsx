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
import { renderHook } from 'wrappedTestingLibrary/hooks';
import { defaultUser } from 'defaultMockValues';

import asMock from 'helpers/mocking/AsMock';
import Routes from 'routing/Routes';
import useCurrentUser from 'hooks/useCurrentUser';
import useSearchConfiguration from 'hooks/useSearchConfiguration';
import useRenderCompletionCallback from 'views/components/widgets/useRenderCompletionCallback';
import EmptyWidgetState from 'views/components/widgets/EmptyWidgetState';

import useGeneralMetricsWidgets from './hooks/useGeneralMetricsWidgets';
import { numberWidget, OPEN_WELCOME_EMPTY_STATE } from './welcomeWidgetBuilders';

jest.mock('hooks/useCurrentUser');
jest.mock('hooks/useSearchConfiguration');
jest.mock('views/components/widgets/useRenderCompletionCallback');
jest.mock('mermaid', () => ({
  __esModule: true,
  default: { initialize: jest.fn(), render: jest.fn() },
}));

describe('Open welcome empty state', () => {
  beforeEach(() => {
    asMock(useCurrentUser).mockReturnValue(defaultUser);
    asMock(useSearchConfiguration).mockReturnValue({ config: undefined, refresh: () => {}, isInitialLoading: false });
    asMock(useRenderCompletionCallback).mockReturnValue(() => {});
  });

  it('links to the inputs and collectors overview, separating the title from the text', () => {
    expect(OPEN_WELCOME_EMPTY_STATE).toContain(`[Input](${Routes.SYSTEM.INPUTS})`);
    expect(OPEN_WELCOME_EMPTY_STATE).toContain(`[Collector](${Routes.SYSTEM.COLLECTORS.OVERVIEW})`);
    expect(OPEN_WELCOME_EMPTY_STATE).toMatch(/^\*\*No data available\*\*\n\nNo data in the last day/);
  });

  it('defaults to the welcome text on number widgets, so the security welcome page gets it too', () => {
    const { widget } = numberWidget({ title: 'Messages Today', timeRange: { type: 'relative', from: 86400 } });

    expect(widget.emptyState).toBe(OPEN_WELCOME_EMPTY_STATE);
  });

  it.each([false, true])('is set on all general metrics widgets (topSourcesOnly: %s)', (topSourcesOnly) => {
    const { result } = renderHook(() => useGeneralMetricsWidgets(topSourcesOnly));

    expect(result.current.length).toBeGreaterThan(0);

    result.current.forEach(({ widget }) => {
      expect(widget.emptyState).toBe(OPEN_WELCOME_EMPTY_STATE);
    });
  });

  it('renders the text with links to the inputs and collectors pages', async () => {
    const { widget } = numberWidget({
      title: 'Messages Today',
      timeRange: { type: 'relative', from: 86400 },
      emptyState: OPEN_WELCOME_EMPTY_STATE,
    });

    render(<EmptyWidgetState widget={widget}>{null}</EmptyWidgetState>);

    expect(await screen.findByText('No data available')).toBeInTheDocument();
    expect(screen.queryByText('No data found')).not.toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Input' })).toHaveAttribute('href', Routes.SYSTEM.INPUTS);
    expect(screen.getByRole('link', { name: 'Collector' })).toHaveAttribute(
      'href',
      Routes.SYSTEM.COLLECTORS.OVERVIEW,
    );
  });
});
