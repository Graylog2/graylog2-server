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

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.jakarta.rs.json.JacksonXmlBindJsonProvider;
import jakarta.ws.rs.NotAuthorizedException;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.core.SecurityContext;
import org.graylog.mcp.server.McpRestResource;
import org.graylog.mcp.server.McpService;
import org.graylog2.plugin.cluster.ClusterConfigService;
import org.junit.jupiter.api.Test;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Application;
import jakarta.ws.rs.core.Response;
import org.glassfish.hk2.utilities.binding.AbstractBinder;
import org.glassfish.jersey.server.ResourceConfig;
import org.glassfish.jersey.test.JerseyTest;
import org.glassfish.jersey.test.TestProperties;
import org.graylog.mcp.oauth.McpOAuthService;
import org.graylog.mcp.oauth.McpOAuthUrls;
import org.graylog2.configuration.HttpConfiguration;
import org.graylog2.shared.bindings.GuiceInjectorHolder;
import org.graylog2.shared.users.UserService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URI;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class McpOAuthResponseFilterTest extends JerseyTest {
    @Path("/other")
    public static class OtherResource {
        @GET
        public String get() {
            return "other";
        }
    }

    public static class UnauthenticatedMcpResource extends McpRestResource {
        public UnauthenticatedMcpResource() {
            super(mock(ClusterConfigService.class), mock(McpService.class), mock(SecurityContext.class));
        }

        @Override
        public Response get() {
            throw new NotAuthorizedException("Basic realm=\"Graylog Server\"");
        }
    }

    public static class ConflictingHeadersFilter implements ContainerResponseFilter {
        @Override
        public void filter(ContainerRequestContext requestContext, ContainerResponseContext responseContext) {
            if (requestContext.getUriInfo().getPath().equals("other")) {
                return;
            }
            responseContext.getHeaders().add("Cache-Control", "no-cache");
            responseContext.getHeaders().add("Access-Control-Allow-Origin", "https://vscode.dev");
            responseContext.getHeaders().add("Access-Control-Allow-Credentials", true);
        }
    }

    @BeforeAll
    static void setUpInjector() {
        GuiceInjectorHolder.createInjector(List.of());
    }

    @Override
    protected Application configure() {
        forceSet(TestProperties.CONTAINER_PORT, "0");
        final HttpConfiguration httpConfiguration = mock(HttpConfiguration.class);
        when(httpConfiguration.getHttpExternalUri()).thenReturn(URI.create("https://graylog.example.com/"));
        final McpOAuthService oauthService = mock(McpOAuthService.class);
        when(oauthService.oauthAvailable()).thenReturn(true);
        final McpOAuthUrls urls = new McpOAuthUrls(httpConfiguration);

        return new ResourceConfig(OtherResource.class, UnauthenticatedMcpResource.class, McpOAuthResponseFilter.class,
                ConflictingHeadersFilter.class, JacksonXmlBindJsonProvider.class)
                .register(new OAuthResource(oauthService, urls))
                .register(new OAuthMetadataResource(oauthService, urls))
                .register(new OAuthFallbackResource(oauthService, urls))
                .register(new AbstractBinder() {
                    @Override
                    protected void configure() {
                        bind(oauthService).to(McpOAuthService.class);
                        bind(urls).to(McpOAuthUrls.class);
                        bind(mock(UserService.class)).to(UserService.class);
                        bind(httpConfiguration).to(HttpConfiguration.class);
                    }
                });
    }

    @ParameterizedTest
    @ValueSource(strings = {"mcp/oauth/register", "mcp/oauth/token", "mcp/oauth/revoke", ".well-known/oauth-protected-resource",
            ".well-known/oauth-protected-resource/api/mcp", ".well-known/oauth-authorization-server", "register", "token"})
    void answersPreflightWithCorsHeaders(String path) {
        final Response response = target(path).request()
                .header("Origin", "https://vscode.dev")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "content-type, mcp-protocol-version")
                .options();

        assertThat(response.getStatus()).isLessThan(300);
        assertThat(response.getHeaderString("Access-Control-Allow-Origin")).isEqualTo("*");
        assertThat(response.getHeaderString("Access-Control-Allow-Headers")).contains("MCP-Protocol-Version");
    }

    @ParameterizedTest
    @ValueSource(strings = {".well-known/oauth-protected-resource/api/mcp", ".well-known/oauth-authorization-server"})
    void forbidsCachingOfMetadata(String path) {
        final Response response = target(path).request().header(HttpConfiguration.OVERRIDE_HEADER, "https://evil.example/").get();

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getHeaderString("Cache-Control")).isEqualTo("no-store");
    }

    @Test
    void replacesCorsHeadersOfOtherFilters() {
        final Response response = target(".well-known/oauth-authorization-server").request().get();

        assertThat(response.getHeaderString("Access-Control-Allow-Origin")).isEqualTo("*");
        assertThat(response.getHeaderString("Access-Control-Allow-Credentials")).isNull();
    }

    @Test
    void servesOpenIdProviderMetadataAtOpenIdPath() throws Exception {
        final Response response = target(".well-known/openid-configuration").request().get();

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(new ObjectMapper().readValue(response.readEntity(String.class), new TypeReference<Map<String, Object>>() {}))
                .containsEntry("issuer", "https://graylog.example.com")
                .containsEntry("token_endpoint", "https://graylog.example.com/mcp/oauth/token")
                .containsEntry("jwks_uri", "https://graylog.example.com/.well-known/jwks")
                .containsKeys("subject_types_supported", "id_token_signing_alg_values_supported", "code_challenge_methods_supported")
                .doesNotContainKey("authorizationServerMetadata");
    }

    @Test
    void answersMcpPreflightWithCorsHeaders() {
        final Response response = target("mcp").request()
                .header("Origin", "https://vscode.dev")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "authorization, mcp-session-id")
                .options();

        assertThat(response.getStatus()).isLessThan(300);
        assertThat(response.getHeaderString("Access-Control-Allow-Origin")).isEqualTo("*");
        assertThat(response.getHeaderString("Access-Control-Allow-Headers")).contains("Authorization", "Mcp-Session-Id");
    }

    @Test
    void pointsUnauthenticatedMcpClientsToMetadata() {
        final Response response = target("mcp").request().header("Authorization", "Bearer unknown").get();

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getHeaderString("WWW-Authenticate")).isEqualTo(
                "Bearer error=\"invalid_token\", resource_metadata=\"https://graylog.example.com/.well-known/oauth-protected-resource/api/mcp\"");
        assertThat(response.getHeaderString("Access-Control-Allow-Origin")).isEqualTo("*");
        assertThat(response.getHeaderString("Access-Control-Expose-Headers")).contains("WWW-Authenticate");
    }

    @ParameterizedTest
    @ValueSource(strings = {"other"})
    void doesNotAddCorsHeadersToOtherResources(String path) {
        final Response response = target(path).request().header("Origin", "https://evil.example").options();

        assertThat(response.getHeaderString("Access-Control-Allow-Origin")).isNull();
    }
}
