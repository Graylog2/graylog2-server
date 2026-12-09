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
import { PluginStore } from 'graylog-web-plugin/plugin';

import asMock from 'helpers/mocking/AsMock';
import selectEvent from 'helpers/selectEvent';
import AppConfig from 'util/AppConfig';
import { inputs } from 'components/messageloaders/MessageLoaders.fixtures';

import RecentMessageLoader from './RecentMessageLoader';

jest.mock('graylog-web-plugin/plugin', () => ({
  PluginStore: {
    exports: jest.fn(),
  },
}));

jest.mock('components/inputs/useInputTypes', () => () => ({}));

describe('<RecentMessageLoader>', () => {
  it('shows server input select when no forwarder plugin is installed', async () => {
    asMock(PluginStore.exports).mockReturnValue([]);

    render(<RecentMessageLoader onMessageLoaded={jest.fn()} inputs={inputs} />);

    await screen.findByText(/select an input from the list below/i);
    await selectEvent.findSelectInput('server input select');
    await screen.findByText('Select an Input');
    expect(await screen.findByRole('button', { name: /load message/i })).toBeDisabled();
  });

  it('selects input when preselected input id is given', async () => {
    asMock(PluginStore.exports).mockReturnValue([]);

    render(
      <RecentMessageLoader onMessageLoaded={jest.fn()} inputs={inputs} selectedInputId="5c26a37b3885e50480aa12a2" />,
    );

    await screen.findByText(/click on "load message" to load/i);
    expect(await screen.findByLabelText('server input select')).toBeDisabled();
    await screen.findByText(/syslog udp/i);
    expect(await screen.findByRole('button', { name: /load message/i })).toBeEnabled();
  });

  describe('with forwarder plugin installed', () => {
    beforeEach(() => {
      asMock(PluginStore.exports).mockImplementation(
        (type) =>
          ({
            forwarder: [
              {
                messageLoaders: {
                  ForwarderInputDropdown: () => <>Forwarder Inputs</>,
                },
              },
            ],
          })[type],
      );
    });

    it('allows user to select between server and forwarder input on premise', async () => {
      render(<RecentMessageLoader onMessageLoaded={jest.fn()} inputs={inputs} />);

      await screen.findByText('Select an Input type');

      await selectEvent.chooseOption('input type select', 'Server Input');

      await screen.findByText(/select an input from the list below/i);
      await selectEvent.findSelectInput('server input select');
      await screen.findByText('Select an Input');
      await screen.findByRole('button', { name: /load message/i });
      expect(screen.queryByText(/select an input profile from the list/i)).not.toBeInTheDocument();
      expect(screen.queryByText(/forwarder inputs/i)).not.toBeInTheDocument();

      await selectEvent.chooseOption('input type select', 'Forwarder Input');

      await screen.findByText(/select an input profile from the list/i);
      await screen.findByText(/forwarder inputs/i);
      expect(screen.queryByRole('combobox', { name: /server input select/i })).not.toBeInTheDocument();
    });

    it('preselects server input type when selectedInputId is in inputs', async () => {
      render(
        <RecentMessageLoader onMessageLoaded={jest.fn()} inputs={inputs} selectedInputId="5c26a37b3885e50480aa12a2" />,
      );

      await screen.findByText('Server Input');
      expect(await screen.findByLabelText('input type select')).toBeDisabled();
      await screen.findByText(/click on "load message" to load/i);

      await screen.findByText(/syslog udp/i);
      expect(await screen.findByLabelText('server input select')).toBeDisabled();
      await screen.findByRole('button', { name: /load message/i });
    });

    it('preselects forwarder input type when selectedInputId is not in inputs', async () => {
      render(
        <RecentMessageLoader onMessageLoaded={jest.fn()} inputs={inputs} selectedInputId="5c26a37b3885e50480aa12a4" />,
      );

      await screen.findByText('Forwarder Input');
      expect(await screen.findByLabelText('input type select')).toBeDisabled();
      await screen.findByText(/click on "load message" to load/i);

      await screen.findByText(/forwarder inputs/i);
    });

    it('shows only forwarder input select on cloud', async () => {
      asMock(AppConfig.isCloud).mockImplementation(() => true);

      render(<RecentMessageLoader onMessageLoaded={jest.fn()} inputs={inputs} />);

      await screen.findByText(/select an input profile from the list/i);
      await screen.findByText(/forwarder inputs/i);

      expect(screen.queryByRole('combobox', { name: /server input select/i })).not.toBeInTheDocument();
      expect(screen.queryByText('Select an Input')).not.toBeInTheDocument();
      expect(screen.queryByRole('button', { name: /load message/i })).not.toBeInTheDocument();
    });
  });
});
