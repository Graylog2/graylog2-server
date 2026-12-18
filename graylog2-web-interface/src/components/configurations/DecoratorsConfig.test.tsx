/*
 * Copyright (C) 2026 Graylog, Inc.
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
import userEvent from '@testing-library/user-event';

import { SearchDecorators } from '@graylog/server-api';

import asMock from 'helpers/mocking/AsMock';
import type { Decorator } from 'views/components/messagelist/decorators/Types';

import DecoratorsConfig from './DecoratorsConfig';
import DecoratorsUpdater from './decorators/DecoratorsUpdater';

jest.mock('@graylog/server-api', () => ({
  SearchDecorators: {
    get: jest.fn(),
    getAvailable: jest.fn(() => Promise.resolve({})),
  },
}));
jest.mock('api/streams', () => ({
  fetchStreams: jest.fn(() => Promise.resolve([])),
}));

jest.mock('./decorators/DecoratorsUpdater', () => jest.fn(() => Promise.resolve()));
jest.mock('./decorators/FormatDecorator', () => jest.fn((d) => ({ id: d.id, title: d.id })));
// The summary of configured decorators is not under test here.
jest.mock('lodash/groupBy', () => () => ({}));
jest.mock('views/components/messagelist/decorators/DecoratorList', () => () => <span />);
jest.mock('util/UserNotification', () => ({ success: jest.fn(), error: jest.fn() }));

const decorator = (id: string, order: number): Decorator => ({ id, type: 'dummy', order, stream: null, config: {} });

describe('DecoratorsConfig', () => {
  const saveConfiguration = async () => {
    await userEvent.click(await screen.findByRole('button', { name: /edit configuration/i }));
    await userEvent.click(await screen.findByRole('button', { name: /update configuration/i }));
    await waitFor(() =>
      expect(screen.queryByRole('button', { name: /update configuration/i })).not.toBeInTheDocument(),
    );
  };

  it('shows and saves the current decorators when the dialog is opened again after a save', async () => {
    const initial = [decorator('a', 0)];
    const refetched = [decorator('a', 0), decorator('b', 1)];

    asMock(SearchDecorators.get).mockResolvedValueOnce(initial).mockResolvedValue(refetched);
    render(<DecoratorsConfig />);

    await saveConfiguration();

    expect(DecoratorsUpdater).toHaveBeenLastCalledWith(initial, initial);

    await saveConfiguration();

    expect(DecoratorsUpdater).toHaveBeenLastCalledWith(refetched, refetched);
  });
});
