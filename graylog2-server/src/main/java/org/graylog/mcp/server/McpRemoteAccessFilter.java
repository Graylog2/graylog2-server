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
package org.graylog.mcp.server;

import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.graylog.mcp.config.McpConfiguration;
import org.graylog2.plugin.cluster.ClusterConfigService;

/**
 * Rejects MCP requests while remote access is disabled, before authentication. Otherwise, unauthenticated clients
 * would get a 401 and start an OAuth sign-in that can't succeed.
 */
@Priority(Priorities.AUTHENTICATION - 20)
public class McpRemoteAccessFilter implements ContainerRequestFilter {
    private final ClusterConfigService clusterConfigService;

    @Inject
    public McpRemoteAccessFilter(ClusterConfigService clusterConfigService) {
        this.clusterConfigService = clusterConfigService;
    }

    @Override
    public void filter(ContainerRequestContext requestContext) {
        if (!clusterConfigService.getOrDefault(McpConfiguration.class, McpConfiguration.DEFAULT_VALUES).enableRemoteAccess()) {
            requestContext.abortWith(Response.status(Response.Status.FORBIDDEN)
                    .type(MediaType.TEXT_PLAIN_TYPE)
                    .entity(McpConfiguration.REMOTE_ACCESS_DISABLED_MESSAGE)
                    .build());
        }
    }
}
