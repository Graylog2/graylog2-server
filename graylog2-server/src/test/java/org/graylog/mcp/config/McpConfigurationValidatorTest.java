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

import org.graylog2.plugin.validate.ConfigValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class McpConfigurationValidatorTest {
    private final McpConfigurationValidator validator = new McpConfigurationValidator();

    private static McpConfiguration config(Duration accessTokenTtl, Duration refreshTokenTtl) {
        return McpConfiguration.create(true, false, false, true, accessTokenTtl, refreshTokenTtl, null);
    }

    @ParameterizedTest
    @ValueSource(strings = {"PT0S", "PT-1M"})
    void rejectsNonPositiveTokenLifetimes(String ttl) {
        assertThatThrownBy(() -> validator.validate(config(Duration.parse(ttl), null)))
                .isInstanceOf(ConfigValidationException.class)
                .hasMessageContaining("access token");
        assertThatThrownBy(() -> validator.validate(config(null, Duration.parse(ttl))))
                .isInstanceOf(ConfigValidationException.class)
                .hasMessageContaining("refresh token");
    }

    @ParameterizedTest
    @ValueSource(strings = {"PT1S", "P30D"})
    void acceptsPositiveTokenLifetimes(String ttl) {
        assertThatCode(() -> validator.validate(config(Duration.parse(ttl), Duration.parse(ttl)))).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {"javascript:alert(1)//", "JavaScript:", " javascript:alert(1)", "java\tscript:alert(1)", "data:text/html,hi"})
    void rejectsAllowedRedirectUrisWithForbiddenSchemes(String uri) {
        final McpConfiguration config = McpConfiguration.create(true, false, false, true, null, null, List.of(uri));

        assertThatThrownBy(() -> validator.validate(config))
                .isInstanceOf(ConfigValidationException.class)
                .hasMessageContaining("redirect URI");
    }

    @Test
    void acceptsAllowedRedirectUrisWithOtherSchemes() {
        final McpConfiguration config = McpConfiguration.create(true, false, false, true, null, null,
                List.of("https://claude.ai/api/mcp/auth_callback", "vscode:", "com.example.app:/callback"));

        assertThatCode(() -> validator.validate(config)).doesNotThrowAnyException();
    }
}
