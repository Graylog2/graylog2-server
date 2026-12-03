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

import jakarta.inject.Inject;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.container.ResourceInfo;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.core.Response;
import org.glassfish.jersey.server.ExtendedUriInfo;
import org.glassfish.jersey.server.model.Resource;
import org.graylog.mcp.oauth.McpOAuthService;
import org.graylog.mcp.oauth.McpOAuthUrls;
import org.graylog.mcp.server.McpRestResource;

import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Points unauthenticated MCP clients to the OAuth discovery endpoint (RFC 9728 section 5.1), allows browser-based
 * MCP clients to call the OAuth endpoints and keeps their responses out of caches.
 */
public class McpOAuthResponseFilter implements ContainerResponseFilter {
    private static final Set<Class<?>> OAUTH_RESOURCES = Set.of(OAuthResource.class, OAuthMetadataResource.class, OAuthFallbackResource.class);

    private final ResourceInfo resourceInfo;
    private final McpOAuthService oauthService;
    private final McpOAuthUrls urls;

    @Inject
    public McpOAuthResponseFilter(@Context ResourceInfo resourceInfo, McpOAuthService oauthService, McpOAuthUrls urls) {
        this.resourceInfo = resourceInfo;
        this.oauthService = oauthService;
        this.urls = urls;
    }

    @Override
    public void filter(ContainerRequestContext requestContext, ContainerResponseContext responseContext) {
        final MultivaluedMap<String, Object> headers = responseContext.getHeaders();
        if (isOAuthResource(requestContext)) {
            // The responses contain URLs derived from request headers and must not be served to other clients
            headers.putIfAbsent(HttpHeaders.CACHE_CONTROL, List.of("no-store"));
            // These endpoints don't use cookies, so allowing any origin is safe
            headers.putSingle("Access-Control-Allow-Origin", "*");
            headers.putSingle("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
            headers.putSingle("Access-Control-Allow-Headers", "Content-Type, Authorization, MCP-Protocol-Version");
            headers.putSingle("Access-Control-Max-Age", "86400");
            return;
        }
        final Class<?> resourceClass = resourceInfo.getResourceClass();
        if (resourceClass != null && McpRestResource.class.isAssignableFrom(resourceClass)
                && responseContext.getStatus() == Response.Status.UNAUTHORIZED.getStatusCode()
                && oauthService.oauthAvailable()) {
            final String resourceMetadata = urls.forRequest(requestContext.getHeaders()).protectedResourceMetadata();
            final String authorization = requestContext.getHeaderString(HttpHeaders.AUTHORIZATION);
            final String error = authorization != null && authorization.startsWith("Bearer ") ? "error=\"invalid_token\", " : "";
            headers.putSingle(HttpHeaders.WWW_AUTHENTICATE, f("Bearer %sresource_metadata=\"%s\"", error, resourceMetadata));
        }
    }

    // Jersey answers OPTIONS with generated handlers, so match the resource model instead of the invoked class
    private static boolean isOAuthResource(ContainerRequestContext requestContext) {
        final Resource resource = ((ExtendedUriInfo) requestContext.getUriInfo()).getMatchedModelResource();
        return resource != null && !Collections.disjoint(resource.getHandlerClasses(), OAUTH_RESOURCES);
    }
}
