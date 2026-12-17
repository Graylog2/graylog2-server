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
import { asMock } from 'helpers/mocking';
import fetch from 'logic/rest/FetchProvider';
import UserNotification from 'util/UserNotification';

import { EventDefinitionsActions } from './EventDefinitionsStore';

jest.mock('logic/rest/FetchProvider', () => jest.fn());

jest.mock('util/UserNotification', () => ({
  __esModule: true,
  default: { error: jest.fn(), success: jest.fn() },
}));

const eventDefinition = { id: 'definition-1', title: 'Failed logins', config: {} };

describe('EventDefinitionsStore', () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  describe('update', () => {
    it('rejects the update and shows an error when the handler throws synchronously', async () => {
      const error = new Error('boom');
      asMock(fetch).mockImplementation(() => {
        throw error;
      });

      await expect(EventDefinitionsActions.update(eventDefinition.id, eventDefinition)).rejects.toBe(error);

      expect(UserNotification.error).toHaveBeenCalledTimes(1);
    });

    it('skips the toast for validation failures the form shows inline', async () => {
      const validationFailure = { status: 400, additional: { body: { failed: true, errors: { title: ['Missing'] } } } };
      asMock(fetch).mockRejectedValue(validationFailure);

      await expect(EventDefinitionsActions.update(eventDefinition.id, eventDefinition)).rejects.toBe(validationFailure);

      expect(UserNotification.error).not.toHaveBeenCalled();
    });

    it('shows a toast for a 400 without a response body', async () => {
      const badRequest = { status: 400 };
      asMock(fetch).mockRejectedValue(badRequest);

      await expect(EventDefinitionsActions.update(eventDefinition.id, eventDefinition)).rejects.toBe(badRequest);

      expect(UserNotification.error).toHaveBeenCalledTimes(1);
    });
  });
});
