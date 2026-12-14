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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class McpConfigurationTest {
    @Test
    void explainsWhyOAuthIsUnavailable() {
        assertThat(McpConfiguration.create(false, false, false, true, null, null, null).oauthUnavailableReason())
                .contains(McpConfiguration.REMOTE_ACCESS_DISABLED_MESSAGE);
        assertThat(McpConfiguration.create(true, false, false, false, null, null, null).oauthUnavailableReason())
                .contains(McpConfiguration.OAUTH_DISABLED_MESSAGE);
        assertThat(McpConfiguration.create(true, false, false, true, null, null, null).oauthUnavailableReason())
                .isEmpty();
    }
}
