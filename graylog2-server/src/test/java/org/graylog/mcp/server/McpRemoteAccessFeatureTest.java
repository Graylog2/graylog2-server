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

import jakarta.ws.rs.core.Application;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import org.apache.shiro.authz.annotation.RequiresAuthentication;
import org.glassfish.hk2.utilities.binding.AbstractBinder;
import org.glassfish.jersey.server.ResourceConfig;
import org.glassfish.jersey.test.JerseyTest;
import org.glassfish.jersey.test.TestProperties;
import org.graylog.mcp.config.McpConfiguration;
import org.graylog.security.certutil.InMemoryClusterConfigService;
import org.graylog2.shared.bindings.GuiceInjectorHolder;
import org.graylog2.shared.security.ShiroSecurityBinding;
import org.graylog2.shared.users.UserService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class McpRemoteAccessFeatureTest extends JerseyTest {
    private static final InMemoryClusterConfigService CLUSTER_CONFIG_SERVICE = new InMemoryClusterConfigService();

    @RequiresAuthentication
    public static class TestMcpResource extends McpRestResource {
        public TestMcpResource() {
            super(CLUSTER_CONFIG_SERVICE, mock(McpService.class), mock(SecurityContext.class));
        }
    }

    @BeforeAll
    static void setUpInjector() {
        GuiceInjectorHolder.createInjector(List.of());
    }

    @Override
    protected Application configure() {
        forceSet(TestProperties.CONTAINER_PORT, "0");
        return new ResourceConfig()
                .register(TestMcpResource.class)
                .register(ShiroSecurityBinding.class)
                .register(new McpRemoteAccessFeature(new McpRemoteAccessFilter(CLUSTER_CONFIG_SERVICE)))
                .register(new AbstractBinder() {
                    @Override
                    protected void configure() {
                        bind(mock(UserService.class)).to(UserService.class);
                    }
                });
    }

    @Test
    void explainsDisabledRemoteAccessBeforeAuthentication() {
        CLUSTER_CONFIG_SERVICE.write(McpConfiguration.create(false, false, false));

        final Response response = target("mcp").request().get();

        assertThat(response.getStatus()).isEqualTo(Response.Status.FORBIDDEN.getStatusCode());
        assertThat(response.readEntity(String.class)).isEqualTo(McpConfiguration.REMOTE_ACCESS_DISABLED_MESSAGE);
    }

    @Test
    void requiresAuthenticationWhileRemoteAccessIsEnabled() {
        CLUSTER_CONFIG_SERVICE.write(McpConfiguration.create(true, false, false));

        final Response response = target("mcp").request().get();

        assertThat(response.getStatus()).isEqualTo(Response.Status.UNAUTHORIZED.getStatusCode());
    }
}
