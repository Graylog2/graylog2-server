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

import jakarta.ws.rs.core.MultivaluedHashMap;
import org.apache.shiro.authc.AuthenticationException;
import org.apache.shiro.authc.AuthenticationToken;
import org.apache.shiro.subject.Subject;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class ShiroSecurityContextTest {
    private final Subject subject = mock(Subject.class);
    private final AuthenticationToken token = mock(AuthenticationToken.class);
    private final AuthenticationToken fallbackToken = mock(AuthenticationToken.class);

    private ShiroSecurityContext context(AuthenticationToken fallbackToken) {
        return new ShiroSecurityContext(subject, token, fallbackToken, false, "BEARER", new MultivaluedHashMap<>());
    }

    @Test
    void doesNotUseFallbackTokenWhenLoginSucceeds() {
        context(fallbackToken).loginSubject();

        verify(subject).login(token);
        verify(subject, never()).login(fallbackToken);
    }

    @Test
    void usesFallbackTokenWhenLoginFails() {
        doThrow(new AuthenticationException("unknown token")).when(subject).login(token);

        context(fallbackToken).loginSubject();

        verify(subject).login(fallbackToken);
    }

    @Test
    void failsWithOriginalExceptionWhenFallbackFails() {
        final AuthenticationException exception = new AuthenticationException("unknown token");
        doThrow(exception).when(subject).login(token);
        doThrow(new AuthenticationException("no session")).when(subject).login(fallbackToken);

        assertThatThrownBy(() -> context(fallbackToken).loginSubject()).isSameAs(exception);
    }

    @Test
    void failsWithoutFallbackToken() {
        doThrow(new AuthenticationException("unknown token")).when(subject).login(token);

        assertThatThrownBy(() -> context(null).loginSubject()).isInstanceOf(AuthenticationException.class);
    }
}
