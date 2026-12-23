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
const UNSAFE_SCHEMES = ['javascript', 'data', 'vbscript'];

export const isSafeRedirectUri = (redirectUri: string) =>
  // eslint-disable-next-line compat/compat
  !UNSAFE_SCHEMES.includes(new URL(redirectUri).protocol.slice(0, -1));

const redirectToClient = (redirectUri: string) => {
  if (!isSafeRedirectUri(redirectUri)) {
    throw new Error(`Refusing to redirect to ${redirectUri}`);
  }

  window.location.assign(redirectUri);
};

export default redirectToClient;
