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
import userEvent from '@testing-library/user-event';
import { screen, render, waitFor } from 'wrappedTestingLibrary';

import { SystemClusterConfig, SystemMessageProcessors } from '@graylog/server-api';

import asMock from 'helpers/mocking/AsMock';
import UserNotification from 'util/UserNotification';
import ProcessingConfigModalForm from 'components/configurations/message-processors/ProcessingConfigModalForm';
import type { FormConfig, GlobalProcessingConfig } from 'components/configurations/message-processors/Types';

const mockMessageProcessingConfig = {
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
  'disabled_processors': [],
};
const mockTimestampConfig: GlobalProcessingConfig = {
  grace_period: 'PT48H',
};

jest.mock('util/UserNotification', () => ({ success: jest.fn(), error: jest.fn() }));
jest.mock('@graylog/server-api', () => ({
  SystemClusterConfig: { read: jest.fn(), update: jest.fn() },
  SystemMessageProcessors: { config: jest.fn(), updateConfig: jest.fn() },
}));

describe('MessageProcessorsConfig', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    asMock(SystemClusterConfig.update).mockImplementation(async (_key, config) => config);
    asMock(SystemMessageProcessors.updateConfig).mockImplementation(async (config) => config);
  });

  const SUT = ({ formConfig, closeModal = jest.fn() }: { formConfig: FormConfig; closeModal?: () => void }) => (
    <ProcessingConfigModalForm closeModal={closeModal} formConfig={formConfig} />
  );

  it('keeps an edited grace period when clicking outside the dialog', async () => {
    const closeModal = jest.fn();
    const formConfig = {
      ...mockMessageProcessingConfig,
      ...mockTimestampConfig,
      enableFutureTimestampNormalization: true,
    };

    render(<SUT formConfig={formConfig} closeModal={closeModal} />);
    const gracePeriod = await screen.findByRole('textbox', { name: /grace period/i });

    await userEvent.clear(gracePeriod);
    await userEvent.type(gracePeriod, 'P5D');

    // eslint-disable-next-line testing-library/no-node-access -- the backdrop has no role or text to query
    const overlay = document.querySelector('.mantine-Modal-overlay');

    expect(overlay).not.toBeNull();
    await userEvent.click(overlay);
    expect(closeModal).not.toHaveBeenCalled();
    expect(gracePeriod).toHaveValue('P5D');
  });

  it('update configuration timestamp configuration', async () => {
    const formConfig = {
      ...mockMessageProcessingConfig,
      ...mockTimestampConfig,
      enableFutureTimestampNormalization: !!mockTimestampConfig?.grace_period,
    };
    render(<SUT formConfig={formConfig} />);

    await screen.findByRole('heading', {
      name: /update message processors configuration/i,
    });

    const gracePeriod = screen.getByRole('textbox', {
      name: /grace period/i,
    });

    await userEvent.clear(gracePeriod);
    await userEvent.type(gracePeriod, 'P1D');

    await userEvent.click(
      await screen.findByRole('button', {
        name: /update configuration/i,
      }),
    );

    await waitFor(() => {
      expect(SystemClusterConfig.update).toHaveBeenCalledWith(
        'org.graylog2.shared.buffers.processors.TimeStampConfig',
        {
          grace_period: 'P1D',
        },
      );
    });
  });

  it('shows one success notification when saving both configs', async () => {
    const formConfig = {
      ...mockMessageProcessingConfig,
      ...mockTimestampConfig,
      enableFutureTimestampNormalization: !!mockTimestampConfig?.grace_period,
    };
    render(<SUT formConfig={formConfig} />);

    await userEvent.click(await screen.findByRole('button', { name: /update configuration/i }));

    await waitFor(() => expect(SystemMessageProcessors.updateConfig).toHaveBeenCalled());
    await waitFor(() => expect(UserNotification.success).toHaveBeenCalledWith('Configuration updated successfully'));
    expect(UserNotification.success).toHaveBeenCalledTimes(1);
  });

  it('reports the saved part and stays open when the other save fails', async () => {
    asMock(SystemClusterConfig.update).mockRejectedValue(new Error('Forbidden'));
    const closeModal = jest.fn();
    const formConfig = {
      ...mockMessageProcessingConfig,
      ...mockTimestampConfig,
      enableFutureTimestampNormalization: !!mockTimestampConfig?.grace_period,
    };
    render(<SUT formConfig={formConfig} closeModal={closeModal} />);

    const submitButton = await screen.findByRole('button', { name: /update configuration/i });
    await userEvent.click(submitButton);

    await waitFor(() =>
      expect(UserNotification.success).toHaveBeenCalledWith('Message processors updated successfully'),
    );
    expect(UserNotification.success).toHaveBeenCalledTimes(1);
    expect(UserNotification.error).toHaveBeenCalledTimes(1);
    await waitFor(() => expect(submitButton).toBeEnabled());
    expect(closeModal).not.toHaveBeenCalled();
  });

  it('does not save when all processors are disabled in the form', async () => {
    const formConfig = {
      ...mockMessageProcessingConfig,
      ...mockTimestampConfig,
      enableFutureTimestampNormalization: !!mockTimestampConfig?.grace_period,
    };
    render(<SUT formConfig={formConfig} />);

    await screen.findByRole('heading', { name: /update message processors configuration/i });

    for (const { name } of mockMessageProcessingConfig.processor_order) {
      // eslint-disable-next-line no-await-in-loop
      await userEvent.click(screen.getByRole('checkbox', { name: `Enable ${name}` }));
    }

    await screen.findByText(/no active message processor/i);
    expect(screen.getByRole('button', { name: /update configuration/i })).toBeDisabled();
  });

  it('update configuration when timestamp is disabled', async () => {
    const formConfig = {
      ...mockMessageProcessingConfig,
      ...mockTimestampConfig,
      enableFutureTimestampNormalization: !!mockTimestampConfig?.grace_period,
    };
    render(<SUT formConfig={formConfig} />);

    await screen.findByRole('heading', {
      name: /update message processors configuration/i,
    });

    const enableTimestampNormalization = screen.getByRole('checkbox', {
      name: /future timestamp normalization/i,
    });

    await userEvent.click(enableTimestampNormalization);
    await userEvent.tab();

    await userEvent.click(
      await screen.findByRole('button', {
        name: /update configuration/i,
      }),
    );

    await waitFor(() => {
      expect(SystemClusterConfig.update).toHaveBeenCalledWith(
        'org.graylog2.shared.buffers.processors.TimeStampConfig',
        {
          grace_period: undefined,
        },
      );
    });
  });
});
