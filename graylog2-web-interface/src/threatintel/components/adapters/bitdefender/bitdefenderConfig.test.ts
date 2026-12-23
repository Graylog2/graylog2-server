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
import { apiTokenFromInput, isApiTokenSet, prepareBitdefenderConfig } from './bitdefenderConfig';

describe('bitdefenderConfig', () => {
  it('keeps an existing token when editing', () => {
    expect(prepareBitdefenderConfig({ indicator: 'ip', api_token: { is_set: true } })).toEqual({
      indicator: 'ip',
      api_token: { keep_value: true },
    });
  });

  it('starts with an empty token if none is set', () => {
    expect(prepareBitdefenderConfig({ api_token: { is_set: false } })).toEqual({ api_token: { set_value: '' } });
  });

  it('leaves configs without a stored token untouched', () => {
    const config = { api_token: { set_value: 'abc' } };

    expect(prepareBitdefenderConfig(config)).toBe(config);
  });

  it('converts typed tokens', () => {
    expect(apiTokenFromInput('secret')).toEqual({ set_value: 'secret' });
    expect(apiTokenFromInput('')).toEqual({ delete_value: true });
  });

  it('detects whether a token is configured', () => {
    expect(isApiTokenSet({ is_set: true })).toBe(true);
    expect(isApiTokenSet({ keep_value: true })).toBe(true);
    expect(isApiTokenSet({ set_value: '' })).toBe(false);
    expect(isApiTokenSet(undefined)).toBe(false);
  });
});
