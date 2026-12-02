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
import * as Immutable from 'immutable';

import AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import Series from 'views/logic/aggregationbuilder/Series';
import Pivot from 'views/logic/aggregationbuilder/Pivot';
import SortConfig from 'views/logic/aggregationbuilder/SortConfig';
import Direction from 'views/logic/aggregationbuilder/Direction';
import TestStoreProvider from 'views/test/TestStoreProvider';
import useViewsPlugin from 'views/test/testViewsPlugin';
import useExternalValueActions from 'views/hooks/useExternalValueActions';
import asMock from 'helpers/mocking/AsMock';
import AppConfig from 'util/AppConfig';
import TestFieldTypesContextProvider from 'views/components/contexts/TestFieldTypesContextProvider';
import GenericPlot from 'views/components/visualizations/GenericPlot';

import { oneRowPivotOneColumnPivot, oneRowPivot } from './fixtures';

import PieVisualization from '../PieVisualization';

const effectiveTimerange = {
  type: 'absolute',
  from: '2022-04-27T12:15:59.633Z',
  to: '2022-04-27T12:20:59.633Z',
} as const;

jest.mock('views/hooks/useExternalValueActions');
jest.mock('../../GenericPlot', () =>
  jest.fn(jest.requireActual('helpers/mocking/MockComponent').default('GenericPlot')),
);
const SimplePieVisualization = (props: Pick<React.ComponentProps<typeof PieVisualization>, 'config' | 'data'>) => (
  <TestStoreProvider>
    <TestFieldTypesContextProvider>
      <PieVisualization
        effectiveTimerange={effectiveTimerange}
        fields={Immutable.List()}
        toggleEdit={() => {}}
        height={800}
        width={600}
        setLoadingState={() => {}}
        onChange={() => {}}
        {...props}
      />
    </TestFieldTypesContextProvider>
  </TestStoreProvider>
);

describe('PieVisualization', () => {
  const openActionsDropdown = async () => {
    await userEvent.click(await screen.findByText('show'));
    await screen.findByRole('menu');
  };

  useViewsPlugin();

  beforeEach(() => {
    AppConfig.isFeatureEnabled = jest.fn(() => false);

    asMock(useExternalValueActions).mockReturnValue({
      isLoading: false,
      externalValueActions: [],
      isError: false,
    });
    asMock(GenericPlot).mockClear();
  });

  it('keeps the row order provided by the backend when a sort is configured', () => {
    const config = AggregationWidgetConfig.builder()
      .rowPivots([Pivot.createValues(['action'])])
      .series([Series.forFunction('count()')])
      .sort([new SortConfig(SortConfig.PIVOT_TYPE, 'action', Direction.Ascending)])
      .build();
    render(<SimplePieVisualization config={config} data={oneRowPivot} />);

    expect(GenericPlot).toHaveBeenCalledWith(
      expect.objectContaining({
        chartData: [
          expect.objectContaining({
            sort: false,
            direction: 'clockwise',
            labels: ['index', 'show', 'login', 'edit'],
          }),
        ],
      }),
      expect.anything(),
    );
  });

  it('leaves slice order to plotly when no sort is configured', () => {
    const config = AggregationWidgetConfig.builder()
      .rowPivots([Pivot.createValues(['action'])])
      .series([Series.forFunction('count()')])
      .build();
    render(<SimplePieVisualization config={config} data={oneRowPivot} />);

    const [{ chartData }] = asMock(GenericPlot).mock.calls.at(-1);

    expect(chartData[0]).not.toHaveProperty('sort');
    expect(chartData[0]).not.toHaveProperty('direction');
  });

  it('should use correct field in legend for aggregations with one row pivot', async () => {
    const config = AggregationWidgetConfig.builder()
      .rowPivots([Pivot.createValues(['action'])])
      .series([Series.forFunction('count()')])
      .build();
    render(<SimplePieVisualization config={config} data={oneRowPivot} />);
    await openActionsDropdown();

    await screen.findByText('action = show');
  });

  it('should use correct field in legend for aggregations with one row and one column pivot', async () => {
    const config = AggregationWidgetConfig.builder()
      .columnPivots([Pivot.createValues(['controller'])])
      .rowPivots([Pivot.createValues(['action'])])
      .series([Series.forFunction('count()')])
      .build();
    render(<SimplePieVisualization config={config} data={oneRowPivotOneColumnPivot} />);
    await openActionsDropdown();
    await screen.findByText('action = show');
  });
});
