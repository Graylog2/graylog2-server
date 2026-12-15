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
import { render, screen, waitFor } from 'wrappedTestingLibrary';
import * as Immutable from 'immutable';

import AggregationWidgetConfig from 'views/logic/aggregationbuilder/AggregationWidgetConfig';
import Pivot from 'views/logic/aggregationbuilder/Pivot';
import Series from 'views/logic/aggregationbuilder/Series';
import VegaVisualizationConfig from 'views/logic/aggregationbuilder/visualizations/VegaVisualizationConfig';
import type { FieldTypeMappingsList } from 'views/logic/fieldtypes/types';
import asMock from 'helpers/mocking/AsMock';

import VegaVisualization from './VegaVisualization';
import renderVega from './renderVega';

jest.mock('./renderVega');

const data = {
  chart: [
    {
      source: 'leaf' as const,
      key: ['a'],
      values: [{ source: 'row-leaf' as const, key: ['count()'], value: 3, rollup: true }],
    },
  ],
};

const configWith = (spec: string) =>
  AggregationWidgetConfig.builder()
    .rowPivots([Pivot.createValues(['source'])])
    .series([Series.forFunction('count()')])
    .visualization('vega')
    .visualizationConfig(VegaVisualizationConfig.create(spec))
    .build();

const SUT = ({ spec }: { spec: string }) => (
  <VegaVisualization
    config={configWith(spec)}
    data={data}
    effectiveTimerange={{ type: 'absolute', from: '2026-12-14T10:00:00.000Z', to: '2026-12-14T10:05:00.000Z' }}
    fields={Immutable.List() as FieldTypeMappingsList}
    height={200}
    width={400}
    onChange={() => {}}
    setLoadingState={() => {}}
    toggleEdit={() => {}}
  />
);

describe('VegaVisualization', () => {
  const finalize = jest.fn();

  beforeEach(() => {
    jest.clearAllMocks();
    asMock(renderVega).mockResolvedValue({ finalize });
  });

  it('explains the available data without a specification', async () => {
    render(<SUT spec="" />);

    await screen.findByText(/enter a vega specification/i);
    await screen.findByText('source, count()');

    expect(renderVega).not.toHaveBeenCalled();
  });

  it('renders the specification with the aggregation data', async () => {
    const { unmount } = render(<SUT spec='{"marks": [{"type": "rect", "from": {"data": "aggregation"}}]}' />);

    await waitFor(() =>
      expect(renderVega).toHaveBeenCalledWith(
        expect.any(HTMLElement),
        expect.objectContaining({
          width: 400,
          height: 200,
          data: [{ name: 'aggregation', values: [{ source: 'a', 'count()': 3 }] }],
          marks: [{ type: 'rect', from: { data: 'aggregation' } }],
        }),
        expect.objectContaining({ background: 'transparent' }),
        expect.any(Function),
        expect.any(Function),
      ),
    );

    unmount();

    expect(finalize).toHaveBeenCalled();
  });

  it('shows invalid JSON', async () => {
    render(<SUT spec='{"marks": ' />);

    await screen.findByText(/the vega specification is no valid json/i);

    expect(renderVega).not.toHaveBeenCalled();
  });

  it('lists URLs which are not allowlisted', async () => {
    asMock(renderVega).mockImplementation(async (_container, _spec, _config, _isAllowlisted, onBlocked) => {
      onBlocked('https://evil.example.org/collect');

      return { finalize };
    });

    render(<SUT spec='{"data": [{"name": "other", "url": "https://evil.example.org/collect"}]}' />);

    await screen.findByText('Blocked URLs which are not in the URL allowlist: https://evil.example.org/collect');
  });

  it('shows errors of vega', async () => {
    asMock(renderVega).mockRejectedValue(new Error('Unrecognized data set: missing'));

    render(<SUT spec='{"marks": [{"type": "rect", "from": {"data": "missing"}}]}' />);

    await screen.findByText('Unrecognized data set: missing');
  });
});
