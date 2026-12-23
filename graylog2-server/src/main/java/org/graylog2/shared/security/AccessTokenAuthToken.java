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

import com.google.common.base.MoreObjects;
import org.apache.shiro.authc.HostAuthenticationToken;

import java.util.Objects;

public final class AccessTokenAuthToken implements HostAuthenticationToken {
    private final String token;
    private final String host;
    private final boolean acceptsOAuthClientTokens;

    public AccessTokenAuthToken(String token, String host) {
        this(token, host, false);
    }

    /**
     * @param acceptsOAuthClientTokens whether tokens issued to OAuth clients are accepted, which is only the case for MCP
     */
    public AccessTokenAuthToken(String token, String host, boolean acceptsOAuthClientTokens) {
        this.token = token;
        this.host = host;
        this.acceptsOAuthClientTokens = acceptsOAuthClientTokens;
    }

    @Override
    public Object getPrincipal() {
        return token;
    }

    @Override
    public Object getCredentials() {
        return null;
    }

    public String getToken() {
        return token;
    }

    @Override
    public String getHost() {
        return host;
    }

    public boolean acceptsOAuthClientTokens() {
        return acceptsOAuthClientTokens;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AccessTokenAuthToken that = (AccessTokenAuthToken) o;
        return acceptsOAuthClientTokens == that.acceptsOAuthClientTokens &&
                Objects.equals(token, that.token) &&
                Objects.equals(host, that.host);
    }

    @Override
    public int hashCode() {
        return Objects.hash(token, host, acceptsOAuthClientTokens);
    }

    @Override
    public String toString() {
        return MoreObjects.toStringHelper(this)
                .add("hashcode", hashCode())
                .add("host", host)
                .toString();
    }
}
