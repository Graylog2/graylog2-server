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
package org.graylog2.shared.security;

/**
 * Implemented by REST resources that can accept access tokens via {@code Authorization: Bearer <token>}.
 * <p>
 * Other resources ignore bearer tokens, so bearer tokens forwarded by reverse proxies don't shadow trusted header
 * authentication. Resources should only accept them while needed, for the same reason.
 * <p>
 * Access tokens issued to OAuth clients are only accepted as bearer tokens, so they can only be used for resources
 * implementing this. Only implement it in resources meant for MCP clients.
 */
public interface AcceptsBearerAccessToken {
    /**
     * @return whether bearer access tokens are accepted for the current request
     */
    boolean acceptsBearerAccessToken();
}
