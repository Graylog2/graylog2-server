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
package org.graylog.mcp.oauth.rest;

import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.core.Response;
import org.glassfish.jersey.server.ExtendedUriInfo;
import org.glassfish.jersey.server.model.Resource;
import org.graylog.mcp.oauth.McpOAuthService;
import org.graylog.mcp.oauth.McpOAuthUrls;
import org.graylog.mcp.server.McpRestResource;

import java.util.Collections;
import java.util.Set;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Points unauthenticated MCP clients to the OAuth discovery endpoint (RFC 9728 section 5.1), allows browser-based
 * MCP clients to call the MCP and OAuth endpoints and keeps OAuth responses out of caches.
 */
// Runs after the response filters with default priority, so the headers of CORSFilter and XHRFilter get replaced
@Priority(Priorities.USER - 1)
public class McpOAuthResponseFilter implements ContainerResponseFilter {
    private static final Set<Class<?>> OAUTH_RESOURCES = Set.of(OAuthResource.class, OAuthMetadataResource.class, OAuthFallbackResource.class);
    private static final String BEARER_PREFIX = "Bearer ";

    private final McpOAuthService oauthService;
    private final McpOAuthUrls urls;

    @Inject
    public McpOAuthResponseFilter(McpOAuthService oauthService, McpOAuthUrls urls) {
        this.oauthService = oauthService;
        this.urls = urls;
    }

    @Override
    public void filter(ContainerRequestContext requestContext, ContainerResponseContext responseContext) {
        final MultivaluedMap<String, Object> headers = responseContext.getHeaders();
        final Set<Class<?>> handlerClasses = handlerClasses(requestContext);
        if (!Collections.disjoint(handlerClasses, OAUTH_RESOURCES)) {
            // The responses contain URLs derived from request headers and must not be served to other clients
            headers.putSingle(HttpHeaders.CACHE_CONTROL, "no-store");
            allowCrossOriginRequests(headers);
            return;
        }
        if (handlerClasses.stream().anyMatch(McpRestResource.class::isAssignableFrom) && oauthService.oauthAvailable()) {
            allowCrossOriginRequests(headers);
            headers.putSingle("Access-Control-Expose-Headers", f("%s, %s", HttpHeaders.WWW_AUTHENTICATE, McpRestResource.HEADER_MCP_SESSION_ID));
            if (responseContext.getStatus() == Response.Status.UNAUTHORIZED.getStatusCode()) {
                final String resourceMetadata = urls.forRequest(requestContext.getHeaders()).protectedResourceMetadata();
                final String authorization = requestContext.getHeaderString(HttpHeaders.AUTHORIZATION);
                final String error = authorization != null && authorization.startsWith(BEARER_PREFIX) ? "error=\"invalid_token\", " : "";
                headers.putSingle(HttpHeaders.WWW_AUTHENTICATE, f("Bearer %sresource_metadata=\"%s\"", error, resourceMetadata));
            }
        }
    }

    // Browsers don't send cookies to these endpoints for another origin, because credentials are not allowed
    private static void allowCrossOriginRequests(MultivaluedMap<String, Object> headers) {
        headers.putSingle("Access-Control-Allow-Origin", "*");
        headers.putSingle("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        headers.putSingle("Access-Control-Allow-Headers", f("Content-Type, Authorization, %s, %s",
                McpRestResource.HEADER_MCP_PROTOCOL_VERSION, McpRestResource.HEADER_MCP_SESSION_ID));
        headers.putSingle("Access-Control-Max-Age", "86400");
        headers.remove("Access-Control-Allow-Credentials");
    }

    // Jersey answers OPTIONS with generated handlers, so match the resource model instead of the invoked class
    private static Set<Class<?>> handlerClasses(ContainerRequestContext requestContext) {
        final Resource resource = ((ExtendedUriInfo) requestContext.getUriInfo()).getMatchedModelResource();
        return resource == null ? Set.of() : resource.getHandlerClasses();
    }
}
