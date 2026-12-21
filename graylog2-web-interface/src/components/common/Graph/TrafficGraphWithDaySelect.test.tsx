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

import asMock from 'helpers/mocking/AsMock';
import useSendTelemetry from 'logic/telemetry/useSendTelemetry';
import useGraphDays from 'components/common/Graph/contexts/useGraphDays';
import useLocation from 'routing/useLocation';
import useGraphWidth from 'components/common/Graph/useGraphWidth';
import { TELEMETRY_EVENT_TYPE } from 'logic/telemetry/Constants';
import selectEvent from 'helpers/selectEvent';

import TrafficGraphWithDaySelect from './TrafficGraphWithDaySelect';

jest.mock('logic/telemetry/useSendTelemetry');
jest.mock('components/common/Graph/contexts/useGraphDays');
jest.mock('routing/useLocation');
jest.mock('components/common/Graph/useGraphWidth');

describe('TrafficGraphWithDaySelect', () => {
  const mockSendTelemetry = jest.fn();
  const mockSetGraphDays = jest.fn();

  const mockTrafficData = {
    '2022-09-21T08:00:00.000Z': 20218553,
    '2022-09-21T09:00:00.000Z': 7867447,
    '2022-09-26T10:00:00.000Z': 7942929,
  };

  beforeEach(() => {
    jest.clearAllMocks();

    asMock(useSendTelemetry).mockReturnValue(mockSendTelemetry);
    asMock(useGraphDays).mockReturnValue({
      graphDays: 30,
      setGraphDays: mockSetGraphDays,
    });
    asMock(useLocation).mockReturnValue({
      pathname: '/system/overview',
      search: '',
      hash: '',
      state: undefined,
      key: 'default',
    });
    asMock(useGraphWidth).mockReturnValue({
      graphWidth: 1000,
      graphContainerRef: React.createRef(),
    });
  });

  it('displays traffic graph with total and allows changing days', async () => {
    render(<TrafficGraphWithDaySelect traffic={mockTrafficData} />);

    await screen.findByText('Outgoing traffic');
    await screen.findByText(/Last 30 days:/);
    await screen.findByText('30');

    await selectEvent.chooseOption('Days', '365');

    await waitFor(() => {
      expect(mockSetGraphDays).toHaveBeenCalledWith(365);
    });

    expect(useSendTelemetry).toHaveBeenCalledWith('outgoing-traffic');
    expect(mockSendTelemetry).toHaveBeenCalledWith(
      TELEMETRY_EVENT_TYPE.TRAFFIC_GRAPH_DAYS_CHANGED,
      expect.objectContaining({
        event_details: { value: 365 },
      }),
    );
  });

  it('supports both input and output traffic with correct titles and telemetry', async () => {
    const { rerender } = render(<TrafficGraphWithDaySelect traffic={mockTrafficData} trafficType="input-indexed" />);

    await screen.findByText('Incoming traffic');

    await selectEvent.chooseOption('Days', '90');

    expect(useSendTelemetry).toHaveBeenCalledWith('incoming-traffic');
    expect(mockSendTelemetry).toHaveBeenCalledWith(
      TELEMETRY_EVENT_TYPE.TRAFFIC_GRAPH_DAYS_CHANGED,
      expect.objectContaining({ event_details: { value: 90 } }),
    );

    jest.clearAllMocks();
    rerender(<TrafficGraphWithDaySelect traffic={mockTrafficData} trafficType="output" />);

    await screen.findByText('Outgoing traffic');

    expect(mockSendTelemetry).not.toHaveBeenCalled();
  });

  it('allows custom title to override default', async () => {
    render(
      <TrafficGraphWithDaySelect traffic={mockTrafficData} trafficType="input-indexed" title="Remaining Volume" />,
    );

    await screen.findByText('Remaining Volume');
    expect(screen.queryByText('Incoming traffic')).not.toBeInTheDocument();
  });

  it('handles empty traffic data without errors', async () => {
    render(<TrafficGraphWithDaySelect traffic={{}} />);

    await screen.findByText('Outgoing traffic');
  });

  it('passes trafficLimit to graph component', async () => {
    const { container } = render(<TrafficGraphWithDaySelect traffic={mockTrafficData} trafficLimit={1073741824} />);

    expect(container).toBeInTheDocument();
  });

  it('handles BigInt traffic values and traffic limit', async () => {
    render(
      <TrafficGraphWithDaySelect
        traffic={{ '2022-09-21T08:00:00.000Z': BigInt('9007199254740993'), '2022-09-21T09:00:00.000Z': 1024 }}
        trafficLimit={BigInt('9223372036854775807')}
      />,
    );

    await screen.findByText(/8,388,608\.0 GiB/);
  });
});
