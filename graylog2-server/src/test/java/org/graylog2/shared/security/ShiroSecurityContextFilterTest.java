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

import org.apache.shiro.authc.UsernamePasswordToken;
import org.apache.shiro.mgt.DefaultSecurityManager;
import org.glassfish.grizzly.http.server.Request;
import org.graylog2.shared.bindings.GuiceInjectorHolder;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import jakarta.inject.Provider;

import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.core.Cookie;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MultivaluedHashMap;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.core.UriInfo;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.WARN)
public class ShiroSecurityContextFilterTest {

    @Mock
    private ContainerRequestContext requestContext;
    @Mock
    private SecurityContext securityContext;

    private ShiroSecurityContextFilter filter;

    @BeforeAll
    public static void setUpInjector() {
        GuiceInjectorHolder.createInjector(Collections.emptyList());
    }

    @BeforeEach
    public void setUp() throws Exception {
        when(securityContext.isSecure()).thenReturn(false);
        when(requestContext.getSecurityContext()).thenReturn(securityContext);
        when(requestContext.getUriInfo()).thenReturn(mock(UriInfo.class));

        final DefaultSecurityManager securityManager = new DefaultSecurityManager();
        final Provider<Request> grizzlyRequestProvider = () -> mock(Request.class);
        filter = new ShiroSecurityContextFilter(securityManager, grizzlyRequestProvider, Collections.emptySet());
    }

    @Test
    public void filterWithoutAuthorizationHeaderShouldDoNothing() throws Exception {
        final MultivaluedHashMap<String, String> headers = new MultivaluedHashMap<>();
        when(requestContext.getHeaders()).thenReturn(headers);

        filter.filter(requestContext);

        final ArgumentCaptor<SecurityContext> argument = ArgumentCaptor.forClass(SecurityContext.class);
        verify(requestContext).setSecurityContext(argument.capture());
        assertThat(argument.getValue()).isExactlyInstanceOf(ShiroSecurityContext.class);
        assertThat(argument.getValue().getAuthenticationScheme()).isNull();
    }

    @Test
    public void filterWithNonBasicAuthorizationHeaderShouldDoNothing() throws Exception {
        final MultivaluedHashMap<String, String> headers = new MultivaluedHashMap<>();
        headers.putSingle(HttpHeaders.AUTHORIZATION, "Foobar");
        when(requestContext.getHeaders()).thenReturn(headers);

        filter.filter(requestContext);

        final ArgumentCaptor<SecurityContext> argument = ArgumentCaptor.forClass(SecurityContext.class);
        verify(requestContext).setSecurityContext(argument.capture());
        assertThat(argument.getValue()).isExactlyInstanceOf(ShiroSecurityContext.class);
        assertThat(argument.getValue().getAuthenticationScheme()).isNull();
    }

    @Test
    public void filterWithMalformedBasicAuthShouldThrowBadRequestException() throws Exception {
        assertThrows(BadRequestException.class, () -> {
            final MultivaluedHashMap<String, String> headers = new MultivaluedHashMap<>();
            headers.putSingle(HttpHeaders.AUTHORIZATION, "Basic ****");
            when(requestContext.getHeaders()).thenReturn(headers);

            filter.filter(requestContext);
        });
    }

    @Test
    public void filterWithBasicAuthAndMalformedCredentialsShouldThrowBadRequestException() throws Exception {
        assertThrows(BadRequestException.class, () -> {
            final MultivaluedHashMap<String, String> headers = new MultivaluedHashMap<>();
            final String credentials = Base64.getEncoder().encodeToString("user_pass".getBytes(StandardCharsets.US_ASCII));
            headers.putSingle(HttpHeaders.AUTHORIZATION, "Basic " + credentials);
            when(requestContext.getHeaders()).thenReturn(headers);

            filter.filter(requestContext);
        });
    }

    @Test
    public void filterWithBasicAuthAndCredentialsShouldCreateShiroSecurityContextWithUsernamePasswordToken() throws Exception {
        final MultivaluedHashMap<String, String> headers = new MultivaluedHashMap<>();
        final String credentials = Base64.getEncoder().encodeToString("user:pass".getBytes(StandardCharsets.US_ASCII));
        headers.putSingle(HttpHeaders.AUTHORIZATION, "Basic " + credentials);
        when(requestContext.getHeaders()).thenReturn(headers);

        filter.filter(requestContext);

        final ArgumentCaptor<ShiroSecurityContext> argument = ArgumentCaptor.forClass(ShiroSecurityContext.class);
        verify(requestContext).setSecurityContext(argument.capture());
        final ShiroSecurityContext securityContext = argument.getValue();
        assertThat(securityContext).isExactlyInstanceOf(ShiroSecurityContext.class);
        assertThat(securityContext.getAuthenticationScheme()).isEqualTo(SecurityContext.BASIC_AUTH);
        assertThat(securityContext.getUsername()).isEqualTo("user");
        assertThat(securityContext.getToken()).isExactlyInstanceOf(UsernamePasswordToken.class);
    }

    @Test
    public void filterWithBasicAuthAndSessionIdShouldCreateShiroSecurityContextWithSessionIdToken() throws Exception {
        final MultivaluedHashMap<String, String> headers = new MultivaluedHashMap<>();
        final String credentials = Base64.getEncoder().encodeToString("test:session".getBytes(StandardCharsets.US_ASCII));
        headers.putSingle(HttpHeaders.AUTHORIZATION, "Basic " + credentials);
        when(requestContext.getHeaders()).thenReturn(headers);

        filter.filter(requestContext);

        final ArgumentCaptor<ShiroSecurityContext> argument = ArgumentCaptor.forClass(ShiroSecurityContext.class);
        verify(requestContext).setSecurityContext(argument.capture());
        final ShiroSecurityContext securityContext = argument.getValue();
        assertThat(securityContext).isExactlyInstanceOf(ShiroSecurityContext.class);
        assertThat(securityContext.getAuthenticationScheme()).isEqualTo(SecurityContext.BASIC_AUTH);
        assertThat(securityContext.getToken()).isExactlyInstanceOf(SessionIdToken.class);
    }

    @Test
    public void filterWithBasicAuthAndTokenShouldCreateShiroSecurityContextWithAccessTokenAuthToken() throws Exception {
        final MultivaluedHashMap<String, String> headers = new MultivaluedHashMap<>();
        final String credentials = Base64.getEncoder().encodeToString("test:token".getBytes(StandardCharsets.US_ASCII));
        headers.putSingle(HttpHeaders.AUTHORIZATION, "Basic " + credentials);
        when(requestContext.getHeaders()).thenReturn(headers);

        filter.filter(requestContext);

        final ArgumentCaptor<ShiroSecurityContext> argument = ArgumentCaptor.forClass(ShiroSecurityContext.class);
        verify(requestContext).setSecurityContext(argument.capture());
        final ShiroSecurityContext securityContext = argument.getValue();
        assertThat(securityContext).isExactlyInstanceOf(ShiroSecurityContext.class);
        assertThat(securityContext.getAuthenticationScheme()).isEqualTo(SecurityContext.BASIC_AUTH);
        assertThat(securityContext.getToken()).isExactlyInstanceOf(AccessTokenAuthToken.class);
        assertThat(((AccessTokenAuthToken) securityContext.getToken()).acceptsOAuthClientTokens()).isFalse();
    }


    @Test
    public void filterWithBasicAuthAndPasswordWithColonShouldCreateShiroSecurityContextWithUsernamePasswordToken() throws Exception {
        final MultivaluedHashMap<String, String> headers = new MultivaluedHashMap<>();
        final String credentials = Base64.getEncoder().encodeToString("user:pass:word".getBytes(StandardCharsets.US_ASCII));
        headers.putSingle(HttpHeaders.AUTHORIZATION, "Basic " + credentials);
        when(requestContext.getHeaders()).thenReturn(headers);

        filter.filter(requestContext);

        final ArgumentCaptor<ShiroSecurityContext> argument = ArgumentCaptor.forClass(ShiroSecurityContext.class);
        verify(requestContext).setSecurityContext(argument.capture());
        final ShiroSecurityContext securityContext = argument.getValue();
        assertThat(securityContext).isExactlyInstanceOf(ShiroSecurityContext.class);
        assertThat(securityContext.getAuthenticationScheme()).isEqualTo(SecurityContext.BASIC_AUTH);
        assertThat(securityContext.getUsername()).isEqualTo("user");
        assertThat(securityContext.getPassword()).isEqualTo("pass:word");
        assertThat(securityContext.getToken()).isExactlyInstanceOf(UsernamePasswordToken.class);
    }

    @Test
    public void filterWithBearerTokenOnOptedInResourceShouldCreateAccessTokenAuthToken() throws Exception {
        final MultivaluedHashMap<String, String> headers = new MultivaluedHashMap<>();
        headers.putSingle(HttpHeaders.AUTHORIZATION, "Bearer secret-token");
        when(requestContext.getHeaders()).thenReturn(headers);
        final UriInfo uriInfo = mock(UriInfo.class);
        when(uriInfo.getMatchedResources()).thenReturn(List.of(new BearerResource(true)));
        when(requestContext.getUriInfo()).thenReturn(uriInfo);

        filter.filter(requestContext);

        final ArgumentCaptor<ShiroSecurityContext> argument = ArgumentCaptor.forClass(ShiroSecurityContext.class);
        verify(requestContext).setSecurityContext(argument.capture());
        final ShiroSecurityContext securityContext = argument.getValue();
        assertThat(securityContext.getToken()).isExactlyInstanceOf(AccessTokenAuthToken.class);
        assertThat(((AccessTokenAuthToken) securityContext.getToken()).getToken()).isEqualTo("secret-token");
        assertThat(((AccessTokenAuthToken) securityContext.getToken()).acceptsOAuthClientTokens()).isTrue();
    }

    @Test
    public void filterWithBearerTokenAndSessionCookieShouldOnlyUseBearerToken() throws Exception {
        final MultivaluedHashMap<String, String> headers = new MultivaluedHashMap<>();
        headers.putSingle(HttpHeaders.AUTHORIZATION, "Bearer foreign-token");
        when(requestContext.getHeaders()).thenReturn(headers);
        when(requestContext.getCookies()).thenReturn(Map.of(ShiroSecurityContextFilter.SESSION_COOKIE_NAME,
                new Cookie.Builder(ShiroSecurityContextFilter.SESSION_COOKIE_NAME).value("session-id").build()));
        final UriInfo uriInfo = mock(UriInfo.class);
        when(uriInfo.getMatchedResources()).thenReturn(List.of(new BearerResource(true)));
        when(requestContext.getUriInfo()).thenReturn(uriInfo);

        filter.filter(requestContext);

        final ArgumentCaptor<ShiroSecurityContext> argument = ArgumentCaptor.forClass(ShiroSecurityContext.class);
        verify(requestContext).setSecurityContext(argument.capture());
        final ShiroSecurityContext securityContext = argument.getValue();
        assertThat(securityContext.getToken()).isExactlyInstanceOf(AccessTokenAuthToken.class);
        assertThat(((AccessTokenAuthToken) securityContext.getToken()).getToken()).isEqualTo("foreign-token");
    }

    @Test
    public void filterWithBearerTokenOnOtherResourceShouldIgnoreIt() throws Exception {
        final MultivaluedHashMap<String, String> headers = new MultivaluedHashMap<>();
        headers.putSingle(HttpHeaders.AUTHORIZATION, "Bearer secret-token");
        when(requestContext.getHeaders()).thenReturn(headers);

        filter.filter(requestContext);

        final ArgumentCaptor<ShiroSecurityContext> argument = ArgumentCaptor.forClass(ShiroSecurityContext.class);
        verify(requestContext).setSecurityContext(argument.capture());
        assertThat(argument.getValue().getToken()).isNotInstanceOf(AccessTokenAuthToken.class);
    }

    @Test
    public void filterWithBearerTokenShouldIgnoreItWhileResourceDoesNotAcceptIt() throws Exception {
        final MultivaluedHashMap<String, String> headers = new MultivaluedHashMap<>();
        headers.putSingle(HttpHeaders.AUTHORIZATION, "Bearer secret-token");
        when(requestContext.getHeaders()).thenReturn(headers);
        final UriInfo uriInfo = mock(UriInfo.class);
        when(uriInfo.getMatchedResources()).thenReturn(List.of(new BearerResource(false)));
        when(requestContext.getUriInfo()).thenReturn(uriInfo);

        filter.filter(requestContext);

        final ArgumentCaptor<ShiroSecurityContext> argument = ArgumentCaptor.forClass(ShiroSecurityContext.class);
        verify(requestContext).setSecurityContext(argument.capture());
        assertThat(argument.getValue().getToken()).isNotInstanceOf(AccessTokenAuthToken.class);
    }

    private record BearerResource(boolean acceptsBearerAccessToken) implements AcceptsBearerAccessToken {}
}
