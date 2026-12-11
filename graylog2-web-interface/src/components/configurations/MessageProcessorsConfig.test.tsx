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
import { screen, render } from 'wrappedTestingLibrary';
import userEvent from '@testing-library/user-event';

import { SystemClusterConfig, SystemMessageProcessors } from '@graylog/server-api';

import asMock from 'helpers/mocking/AsMock';

import MessageProcessorsConfig from './MessageProcessorsConfig';

const mockProcessorConfig = {
  processor_order: [
    {
      name: 'AWS Instance Name Lookup',
      class_name: 'org.graylog.aws.processors.instancelookup.AWSInstanceNameLookupProcessor',
    },
    {
      name: 'Illuminate Processor',
      class_name: 'org.graylog.plugins.illuminate.processing.IlluminateMessageProcessor',
    },
    {
      name: 'GeoIP Resolver',
      class_name: 'org.graylog.plugins.map.geoip.processor.GeoIpProcessor',
    },
    {
      name: 'Message Filter Chain',
      class_name: 'org.graylog2.messageprocessors.MessageFilterChainProcessor',
    },
    {
      name: 'Stream Rule Processor',
      class_name: 'org.graylog2.messageprocessors.StreamMatcherFilterProcessor',
    },
    {
      name: 'Pipeline Processor',
      class_name: 'org.graylog.plugins.pipelineprocessor.processors.PipelineInterpreter',
    },
  ],
  disabled_processors: [],
};
const mockTimestampConfig = {
  grace_period: 'PT48H',
};

jest.mock('@graylog/server-api', () => ({
  SystemClusterConfig: { read: jest.fn(), update: jest.fn() },
  SystemMessageProcessors: { config: jest.fn(), updateConfig: jest.fn() },
}));

const setupUser = () => userEvent.setup({ advanceTimers: jest.advanceTimersByTime });

describe('MessageProcessorsConfig', () => {
  beforeAll(() => jest.useFakeTimers());

  beforeEach(() => {
    asMock(SystemMessageProcessors.config).mockResolvedValue(mockProcessorConfig);
    asMock(SystemClusterConfig.read).mockResolvedValue(mockTimestampConfig);
  });

  afterEach(() => {
    jest.clearAllMocks();
    jest.useRealTimers();
  });

  it('render config view', async () => {
    render(<MessageProcessorsConfig />);

    await screen.findAllByText(/future timestamp normalization:/i);
    await screen.findByRole('cell', { name: /aws instance name lookup/i });

    const editButton = await screen.findByRole('button', { name: /edit configuration/i });

    await setupUser().click(editButton);

    await screen.findByRole('heading', {
      name: /update message processors configuration/i,
    });
  });

  it('shows an error and no edit button when loading the processor config fails', async () => {
    asMock(SystemMessageProcessors.config).mockRejectedValue(new Error('Boom'));

    render(<MessageProcessorsConfig />);

    await screen.findByText(/Could not load the Message Processors configuration. Boom/);

    expect(screen.queryByRole('button', { name: /edit configuration/i })).not.toBeInTheDocument();
  });
});
