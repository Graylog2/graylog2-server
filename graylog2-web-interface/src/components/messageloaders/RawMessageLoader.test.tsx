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
import userEvent from '@testing-library/user-event';

import asMock from 'helpers/mocking/AsMock';
import selectEvent from 'helpers/selectEvent';
import AppConfig from 'util/AppConfig';
import { inputs as inputsFixture } from 'components/messageloaders/MessageLoaders.fixtures';
import { requiredTextField, textField } from 'fixtures/configurationforms';

import RawMessageLoader from './RawMessageLoader';
import useCodecTypes from './useCodecTypes';

jest.mock('hooks/useClusterNodes', () => jest.fn(() => ({ nodes: undefined, clusterId: undefined, nodeCount: 0 })));
jest.mock('./useCodecTypes', () => jest.fn(() => ({})));

const mockInputsArray = inputsFixture.valueSeq().toArray();

jest.mock('hooks/useInputs', () => ({
  ...jest.requireActual('hooks/useInputs'),
  __esModule: true,
  default: jest.fn(() => ({ data: mockInputsArray })),
}));

jest.mock('graylog-web-plugin/plugin', () => ({
  PluginStore: {
    exports: jest.fn(),
  },
}));

describe('<RawMessageLoader.test>', () => {
  it('shows server input select when no forwarder plugin is installed', () => {
    render(<RawMessageLoader onMessageLoaded={jest.fn()} inputIdSelector />);

    expect(screen.getByRole('textbox', { name: /raw message/i })).toBeInTheDocument();
    expect(screen.getByRole('textbox', { name: /source ip address \(optional\)/i })).toBeInTheDocument();
    expect(screen.getByLabelText(/message input/i)).toBeInTheDocument();
    expect(screen.getByText(/select input/i)).toBeInTheDocument();
    expect(screen.getByLabelText(/message codec/i)).toBeInTheDocument();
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
      render(<RawMessageLoader onMessageLoaded={jest.fn()} inputIdSelector />);

      const inputTypeSelect = screen.getByRole('combobox', { name: /select an input type \(optional\)/i });

      expect(inputTypeSelect).toBeInTheDocument();

      await userEvent.selectOptions(inputTypeSelect, ['server']);

      expect(screen.getByLabelText(/message input \(optional\)/i)).toBeInTheDocument();
      expect(screen.getByText(/select input/i)).toBeInTheDocument();
      expect(screen.queryByText(/forwarder inputs/i)).not.toBeInTheDocument();

      await userEvent.selectOptions(inputTypeSelect, ['forwarder']);

      expect(screen.getByText(/forwarder inputs/i)).toBeInTheDocument();
      expect(screen.queryByLabelText(/message input \(optional\)/i)).not.toBeInTheDocument();
      expect(screen.queryByText(/select input/i)).not.toBeInTheDocument();
    });

    it('shows only forwarder input select on cloud', () => {
      asMock(AppConfig.isCloud).mockImplementation(() => true);

      render(<RawMessageLoader onMessageLoaded={jest.fn()} inputIdSelector />);

      expect(screen.getByText(/forwarder inputs/i)).toBeInTheDocument();
    });
  });

  describe('codec configuration field ordering', () => {
    const { position: _ignoredPosition, ...textFieldWithoutPosition } = textField;

    const getRenderedConfigFieldNames = () =>
      screen
        .getAllByRole('textbox')
        .map((input) => input.getAttribute('name'))
        .filter((name): name is string => Boolean(name?.startsWith('configuration[')));

    afterEach(() => {
      asMock(useCodecTypes).mockReturnValue({ data: undefined, isInitialLoading: false });
    });

    it('keeps an optional field before a required field when positions are equal', async () => {
      asMock(useCodecTypes).mockReturnValue({
        isInitialLoading: false,
        data: {
          'test-codec': {
            type: 'test-codec',
            name: 'Test Codec',
            requested_configuration: {
              optional_first: {
                ...textField,
                human_name: 'Optional first',
                position: 1,
              },
              required_second: {
                ...requiredTextField,
                human_name: 'Required second',
                position: 1,
              },
              optional_default: {
                ...textFieldWithoutPosition,
                human_name: 'Optional default',
              },
              required_default: {
                ...requiredTextField,
                human_name: 'Required default',
                position: 100,
              },
            },
          },
        },
      });

      render(<RawMessageLoader onMessageLoaded={jest.fn()} inputIdSelector />);

      await selectEvent.chooseOption('Message codec', 'Test Codec');
      await screen.findByRole('textbox', { name: /optional first/i });

      expect(getRenderedConfigFieldNames()).toEqual([
        'configuration[optional_first]',
        'configuration[required_second]',
        'configuration[optional_default]',
        'configuration[required_default]',
      ]);
    });

    it('orders fields by position including 0 and defaults absent positions to 100', async () => {
      asMock(useCodecTypes).mockReturnValue({
        isInitialLoading: false,
        data: {
          'test-codec': {
            type: 'test-codec',
            name: 'Test Codec',
            requested_configuration: {
              after_default: {
                ...requiredTextField,
                human_name: 'After default',
                position: 150,
              },
              absent_position: {
                ...textFieldWithoutPosition,
                human_name: 'Absent position',
              },
              position_one: {
                ...requiredTextField,
                human_name: 'Position one',
                position: 1,
              },
              position_zero: {
                ...textField,
                human_name: 'Position zero',
                position: 0,
              },
            },
          },
        },
      });

      render(<RawMessageLoader onMessageLoaded={jest.fn()} inputIdSelector />);

      await selectEvent.chooseOption('Message codec', 'Test Codec');
      await screen.findByRole('textbox', { name: /position zero/i });

      expect(getRenderedConfigFieldNames()).toEqual([
        'configuration[position_zero]',
        'configuration[position_one]',
        'configuration[absent_position]',
        'configuration[after_default]',
      ]);
    });
  });
});
