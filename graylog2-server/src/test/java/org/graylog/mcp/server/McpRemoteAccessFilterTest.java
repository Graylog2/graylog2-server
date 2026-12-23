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

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.graylog.mcp.config.McpConfiguration;
import org.graylog.security.certutil.InMemoryClusterConfigService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class McpRemoteAccessFilterTest {
    private final InMemoryClusterConfigService clusterConfigService = new InMemoryClusterConfigService();
    private final McpRemoteAccessFilter filter = new McpRemoteAccessFilter(clusterConfigService);
    private final ContainerRequestContext requestContext = mock(ContainerRequestContext.class);

    @Test
    void rejectsRequestsWithExplanationWhileRemoteAccessIsDisabled() {
        clusterConfigService.write(McpConfiguration.create(false, false, false));

        filter.filter(requestContext);

        final ArgumentCaptor<Response> response = ArgumentCaptor.forClass(Response.class);
        verify(requestContext).abortWith(response.capture());
        assertThat(response.getValue().getStatus()).isEqualTo(Response.Status.FORBIDDEN.getStatusCode());
        assertThat(response.getValue().getMediaType()).isEqualTo(MediaType.TEXT_PLAIN_TYPE);
        assertThat(response.getValue().getEntity()).isEqualTo(McpConfiguration.REMOTE_ACCESS_DISABLED_MESSAGE);
    }

    @Test
    void rejectsRequestsWithoutConfiguration() {
        filter.filter(requestContext);

        verify(requestContext).abortWith(any());
    }

    @Test
    void passesRequestsWhileRemoteAccessIsEnabled() {
        clusterConfigService.write(McpConfiguration.create(true, false, false));

        filter.filter(requestContext);

        verify(requestContext, never()).abortWith(any());
    }
}
