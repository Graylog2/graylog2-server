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
package org.graylog.mcp.config;

import org.graylog.mcp.oauth.RedirectUriPolicy;
import org.graylog2.plugin.validate.ClusterConfigValidator;
import org.graylog2.plugin.validate.ConfigValidationException;

import java.time.Duration;

import static org.graylog2.shared.utilities.StringUtils.f;

public class McpConfigurationValidator implements ClusterConfigValidator {
    @Override
    public void validate(Object configObject) throws ConfigValidationException {
        if (configObject instanceof McpConfiguration config) {
            requirePositive("access", config.oauthAccessTokenTtl());
            requirePositive("refresh", config.oauthRefreshTokenTtl());
            for (String uri : config.oauthAllowedRedirectUris()) {
                if (RedirectUriPolicy.hasForbiddenScheme(uri)) {
                    throw new ConfigValidationException(f("The redirect URI <%s> uses a scheme that is not allowed.", uri));
                }
            }
        }
    }

    private static void requirePositive(String tokenType, Duration ttl) throws ConfigValidationException {
        if (ttl.isZero() || ttl.isNegative()) {
            throw new ConfigValidationException(f("The OAuth %s token lifetime must be greater than zero.", tokenType));
        }
    }
}
