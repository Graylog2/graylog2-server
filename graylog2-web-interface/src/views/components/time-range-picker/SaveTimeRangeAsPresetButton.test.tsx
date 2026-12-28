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
import userEvent from '@testing-library/user-event';
import React from 'react';
import { render, screen, waitFor } from 'wrappedTestingLibrary';
import debounce from 'lodash/debounce';
// eslint-disable-next-line no-restricted-imports
import type { DebouncedFunc } from 'lodash';
import { Formik } from 'formik';

import { SystemClusterConfig } from '@graylog/server-api';

import { asMock } from 'helpers/mocking';
import mockSearchClusterConfig from 'fixtures/searchClusterConfig';
import useSearchConfiguration from 'hooks/useSearchConfiguration';
import type { TimeRange } from 'views/logic/queries/Query';

import SaveTimeRangeAsPresetButton from './SaveTimeRangeAsPresetButton';

jest.mock('hooks/useSearchConfiguration', () => jest.fn());
jest.mock('lodash/debounce', () => jest.fn());
jest.mock('logic/generateId', () => jest.fn(() => 'timerange-id'));
jest.mock('@graylog/server-api', () => ({
  SystemClusterConfig: { read: jest.fn(), update: jest.fn() },
}));
jest.mock('util/UserNotification', () => ({ success: jest.fn(), error: jest.fn() }));

describe('SaveTimeRangeAsPresetButton', () => {
  const SUT = ({ timeRange }: { timeRange: TimeRange }) => (
    <Formik
      initialValues={{ timeRangeTabs: { [timeRange.type]: timeRange }, activeTab: timeRange.type }}
      onSubmit={() => {}}>
      <SaveTimeRangeAsPresetButton />
    </Formik>
  );

  beforeEach(() => {
    asMock(useSearchConfiguration).mockReturnValue({
      config: mockSearchClusterConfig,
      refresh: jest.fn(),
      isInitialLoading: false,
    });

    asMock(debounce as DebouncedFunc<(...args: any) => any>).mockImplementation((fn) => fn);
    asMock(SystemClusterConfig.update).mockImplementation(async (_configClass, config) => config);
  });

  const findOpenButton = () =>
    screen.findByRole('button', {
      name: /save current time range as preset/i,
    });

  it('shows popover on click', async () => {
    render(
      <SUT
        timeRange={{
          type: 'relative',
          from: 300,
        }}
      />,
    );

    const buttonIcon = await findOpenButton();

    await userEvent.click(buttonIcon);

    await screen.findByRole('heading', {
      name: /save as preset/i,
    });
  });

  it('dont shows alert about duplication when there is no similar time range', async () => {
    render(
      <SUT
        timeRange={{
          type: 'relative',
          from: 50,
        }}
      />,
    );

    const buttonIcon = await findOpenButton();

    await userEvent.click(buttonIcon);

    await waitFor(() => {
      expect(screen.queryByText('You already have similar time range in')).not.toBeInTheDocument();
    });
  });

  it('shows alert about duplication when there is similar time range', async () => {
    render(
      <SUT
        timeRange={{
          type: 'relative',
          from: 300,
        }}
      />,
    );

    const buttonIcon = await findOpenButton();

    await userEvent.click(buttonIcon);

    await screen.findByText('You already have similar time range in');
  });

  it('runs action to update config on submitting form', async () => {
    render(
      <SUT
        timeRange={{
          type: 'relative',
          from: 500,
        }}
      />,
    );

    const buttonIcon = await findOpenButton();

    await userEvent.click(buttonIcon);

    const descriptionInput = await screen.findByLabelText('Time range description');
    descriptionInput.focus();

    await userEvent.clear(descriptionInput);
    await userEvent.type(descriptionInput, 'My new time range');

    const submitButton = await screen.findByRole('button', {
      name: /save preset/i,
    });

    await userEvent.click(submitButton);

    await waitFor(() =>
      expect(SystemClusterConfig.update).toHaveBeenCalledWith('org.graylog2.indexer.searches.SearchesClusterConfig', {
        ...mockSearchClusterConfig,
        quick_access_timerange_presets: [
          ...mockSearchClusterConfig.quick_access_timerange_presets,
          {
            id: 'timerange-id',
            description: 'My new time range',
            timerange: {
              type: 'relative',
              from: 500,
            },
          },
        ],
      }),
    );

    expect(submitButton).not.toBeInTheDocument();
  });

  it('disables saving while the search configuration is not loaded', async () => {
    asMock(useSearchConfiguration).mockReturnValue({ config: undefined, refresh: jest.fn(), isInitialLoading: true });

    render(<SUT timeRange={{ type: 'relative', from: 500 }} />);

    expect(await findOpenButton()).toBeDisabled();
  });

  it('not runs action to update config on submitting form when description is empty', async () => {
    render(
      <SUT
        timeRange={{
          type: 'relative',
          from: 500,
        }}
      />,
    );

    await userEvent.click(await findOpenButton());

    const descriptionInput = await screen.findByRole('textbox', {
      name: /time range description/i,
    });
    descriptionInput.focus();

    await userEvent.clear(descriptionInput);

    const submitButton = await screen.findByRole('button', {
      name: /save preset/i,
    });

    await userEvent.click(submitButton);

    await waitFor(() => expect(submitButton).toHaveAttribute('disabled'));
  });
});
