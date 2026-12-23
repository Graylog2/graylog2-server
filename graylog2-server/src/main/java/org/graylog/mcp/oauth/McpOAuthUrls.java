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
package org.graylog.mcp.oauth;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.ws.rs.core.MultivaluedMap;
import org.apache.commons.lang3.StringUtils;
import org.graylog2.configuration.HttpConfiguration;
import org.graylog2.rest.RestTools;

import java.net.URI;
import java.util.Locale;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Builds the externally visible URLs of the MCP OAuth endpoints.
 */
@Singleton
public class McpOAuthUrls {
    private static final String MCP_PATH = "api/mcp";
    private static final String CONSENT_PAGE_PATH = "mcp/oauth-consent";

    private final URI httpExternalUri;

    @Inject
    public McpOAuthUrls(HttpConfiguration httpConfiguration) {
        this.httpExternalUri = httpConfiguration.getHttpExternalUri();
    }

    public Urls forRequest(MultivaluedMap<String, String> headers) {
        final URI externalUri = RestTools.buildExternalUri(headers, httpExternalUri);
        return new Urls(externalUri.isAbsolute() ? externalUri : httpExternalUri);
    }

    /**
     * Checks whether a {@code resource} parameter (RFC 8707) refers to this server's MCP endpoint. Only the path is
     * compared, because clients may reach the server through different host names.
     */
    public static boolean isMcpResource(String resource) {
        try {
            final URI uri = URI.create(resource);
            if (!uri.isAbsolute() || uri.getRawFragment() != null || uri.getPath() == null) {
                return false;
            }
            final String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
            return (scheme.equals("http") || scheme.equals("https")) && StringUtils.removeEnd(uri.getPath(), "/").endsWith(f("/%s", MCP_PATH));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public record Urls(URI base) {
        public Urls {
            // An empty port ("https://example.com:/") would end up in the issuer
            final String authority = base.getRawAuthority();
            if (authority != null && authority.endsWith(":")) {
                base = URI.create(StringUtils.replaceOnce(base.toString(), f("//%s", authority), f("//%s", StringUtils.removeEnd(authority, ":"))));
            }
            if (!base.toString().endsWith("/")) {
                base = URI.create(f("%s/", base));
            }
        }

        public String issuer() {
            return StringUtils.removeEnd(base.toString(), "/");
        }

        public String resource() {
            return base.resolve(MCP_PATH).toString();
        }

        public String authorizationEndpoint() {
            return base.resolve("mcp/oauth/authorize").toString();
        }

        public String tokenEndpoint() {
            return base.resolve("mcp/oauth/token").toString();
        }

        public String registrationEndpoint() {
            return base.resolve("mcp/oauth/register").toString();
        }

        public String revocationEndpoint() {
            return base.resolve("mcp/oauth/revoke").toString();
        }

        public String jwks() {
            return base.resolve(".well-known/jwks").toString();
        }

        public String consentPage() {
            return base.resolve(CONSENT_PAGE_PATH).toString();
        }

        /**
         * Both metadata URLs are below the base URL instead of at the host root (RFC 9728 and RFC 8414 section 3.1),
         * because a proxy serving Graylog below a path prefix does not route the host's well-known URLs to it.
         */
        public String protectedResourceMetadata() {
            return base.resolve(f(".well-known/oauth-protected-resource/%s", MCP_PATH)).toString();
        }

        public String authorizationServerMetadata() {
            return base.resolve(".well-known/oauth-authorization-server").toString();
        }
    }
}
