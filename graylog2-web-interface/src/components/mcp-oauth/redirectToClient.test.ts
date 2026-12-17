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
import { isSafeRedirectUri } from './redirectToClient';

const scheme = (name: string) => `${name}:`;

describe('isSafeRedirectUri', () => {
  it.each(['http://127.0.0.1:3000/cb?code=secret', 'vscode://vscode.github-authentication/did-authenticate?code=x'])(
    'accepts %s',
    (uri) => {
      expect(isSafeRedirectUri(uri)).toBe(true);
    },
  );

  it.each([
    `${scheme('javascript')}alert(1)//?code=x`,
    ` ${scheme('JavaScript')}alert(1)`,
    `java\t${scheme('script')}alert(1)`,
    `${scheme('data')}text/html,hi`,
  ])('rejects %s', (uri) => {
    expect(isSafeRedirectUri(uri)).toBe(false);
  });
});
