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

import com.google.common.base.Strings;
import jakarta.annotation.Priority;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.Cookie;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.core.SecurityContext;
import org.apache.shiro.authc.AuthenticationToken;
import org.apache.shiro.authc.UsernamePasswordToken;
import org.apache.shiro.mgt.DefaultSecurityManager;
import org.apache.shiro.subject.Subject;
import org.apache.shiro.util.ThreadContext;
import org.glassfish.grizzly.http.server.Request;
import org.graylog2.rest.RestTools;
import org.graylog2.utilities.IpSubnet;

import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Provider;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static java.util.Objects.requireNonNull;

// Give this a higher priority so it's run before the authentication filter
@Priority(Priorities.AUTHENTICATION - 10)
public class ShiroSecurityContextFilter implements ContainerRequestFilter {
    public static final String SESSION_COOKIE_NAME = "authentication";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String BEARER_AUTH = "BEARER";

    private final DefaultSecurityManager securityManager;
    private final Provider<Request> grizzlyRequestProvider;
    private final Set<IpSubnet> trustedProxies;

    @Inject
    public ShiroSecurityContextFilter(DefaultSecurityManager securityManager,
                                      Provider<Request> grizzlyRequestProvider,
                                      @Named("trusted_proxies") Set<IpSubnet> trustedProxies) {
        this.securityManager = requireNonNull(securityManager);
        this.grizzlyRequestProvider = grizzlyRequestProvider;
        this.trustedProxies = trustedProxies;
    }

    @Override
    public void filter(ContainerRequestContext requestContext) throws IOException {
        ThreadContext.unbindSubject();
        final boolean secure = requestContext.getSecurityContext().isSecure();
        final MultivaluedMap<String, String> headers = requestContext.getHeaders();
        final Map<String, Cookie> cookies = requestContext.getCookies();
        final Request grizzlyRequest = grizzlyRequestProvider.get();

        final String host = RestTools.getRemoteAddrFromRequest(grizzlyRequest, trustedProxies);
        final String authHeader = headers.getFirst(HttpHeaders.AUTHORIZATION);
        final Set<Class<?>> matchedResources = requestContext.getUriInfo().getMatchedResources().stream()
                .map(Object::getClass).collect(Collectors.toSet());

        final SecurityContext securityContext;
        if (authHeader != null && authHeader.startsWith("Basic")) {
            final String base64UserPass = authHeader.substring(authHeader.indexOf(' ') + 1);
            final String userPass = decodeBase64(base64UserPass);
            final String[] split = userPass.split(":", 2);

            if (split.length != 2) {
                throw new BadRequestException("Invalid credentials in Authorization header");
            }

            securityContext = createSecurityContext(split[0],
                    split[1],
                    secure,
                    SecurityContext.BASIC_AUTH,
                    host,
                    grizzlyRequest.getRemoteAddr(),
                    headers,
                    cookies,
                    matchedResources);

        } else if (authHeader != null && authHeader.startsWith(BEARER_PREFIX) && acceptsBearerAccessToken(matchedResources)) {
            final String remoteAddr = grizzlyRequest.getRemoteAddr();
            final AuthenticationToken bearerToken = new AccessTokenAuthToken(authHeader.substring(BEARER_PREFIX.length()).trim(), host);
            // The bearer token might not be meant for us, e.g. when an authenticating proxy forwards its own token.
            final AuthenticationToken fallbackToken = createAuthenticationToken(null, null, host, remoteAddr, cookies, matchedResources);
            securityContext = new ShiroSecurityContext(buildSubject(host), bearerToken, fallbackToken, secure, BEARER_AUTH, headers);
        } else {
            securityContext = createSecurityContext(null, null, secure, null, host,
                    grizzlyRequest.getRemoteAddr(),
                    headers,
                    cookies,
                    matchedResources);
        }

        requestContext.setSecurityContext(securityContext);
    }

    private boolean acceptsBearerAccessToken(Set<Class<?>> matchedResources) {
        return matchedResources.stream().anyMatch(resource -> resource.isAnnotationPresent(AcceptsBearerAccessToken.class));
    }

    private String decodeBase64(String s) {
        try {
            return new String(Base64.getDecoder().decode(s), StandardCharsets.US_ASCII);
        } catch (IllegalArgumentException e) {
            return "";
        }
    }

    private SecurityContext createSecurityContext(String userName,
                                                  String credential,
                                                  boolean isSecure,
                                                  String authcScheme,
                                                  String host,
                                                  String remoteAddr,
                                                  MultivaluedMap<String, String> headers,
                                                  Map<String, Cookie> cookies,
                                                  Set<Class<?>> matchedResources) {
        final AuthenticationToken authToken = createAuthenticationToken(userName, credential, host, remoteAddr, cookies,
                matchedResources);

        return new ShiroSecurityContext(buildSubject(host), authToken, isSecure, authcScheme, headers);
    }

    private Subject buildSubject(String host) {
        return new Subject.Builder(securityManager)
                .host(host)
                .sessionCreationEnabled(true)
                .buildSubject();
    }

    private AuthenticationToken createAuthenticationToken(String userName, String credential, String host,
                                                          String remoteAddr, Map<String, Cookie> cookies,
                                                          Set<Class<?>> matchedResources) {
        if ("session".equalsIgnoreCase(credential)) {
            return new SessionIdToken(userName, host, remoteAddr);
        }
        if ("token".equalsIgnoreCase(credential)) {
            return new AccessTokenAuthToken(userName, host);
        }
        if (cookies.containsKey(SESSION_COOKIE_NAME)) {
            final Cookie authenticationCookie = cookies.get(SESSION_COOKIE_NAME);
            return new SessionIdToken(authenticationCookie.getValue(), host, remoteAddr);
        }
        if (!Strings.isNullOrEmpty(userName) && !Strings.isNullOrEmpty(credential)) {
            return new UsernamePasswordToken(userName, credential, host);
        }

        return new PossibleTrustedHeaderToken(host, remoteAddr, matchedResources);
    }
}
