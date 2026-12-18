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

import org.graylog2.plugin.cluster.ClusterConfigService;
import org.graylog2.security.encryption.EncryptedValueService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class V20261214120000_GenerateMcpOAuthSecretTest {
    private final ClusterConfigService clusterConfigService = mock(ClusterConfigService.class);
    private final EncryptedValueService encryptedValueService = new EncryptedValueService("password-secret-of-sufficient-length");
    private final V20261214120000_GenerateMcpOAuthSecret migration = new V20261214120000_GenerateMcpOAuthSecret(clusterConfigService, encryptedValueService);

    @Test
    void createsEncryptedRandomSecret() {
        migration.upgrade();

        final ArgumentCaptor<McpOAuthSecret> written = ArgumentCaptor.forClass(McpOAuthSecret.class);
        verify(clusterConfigService).writeIfAbsent(written.capture());
        final byte[] secret = Base64.getDecoder().decode(encryptedValueService.decrypt(written.getValue().secret()));
        assertThat(secret).hasSize(64);

        when(clusterConfigService.get(McpOAuthSecret.class)).thenReturn(written.getValue());
        final McpOAuthKeys keys = new McpOAuthKeys(clusterConfigService, encryptedValueService);
        assertThat(keys.hmac("label").hashInt(1)).isEqualTo(new McpOAuthKeys(() -> secret).hmac("label").hashInt(1));
    }

    @Test
    void keepsExistingSecret() {
        when(clusterConfigService.get(McpOAuthSecret.class)).thenReturn(new McpOAuthSecret(encryptedValueService.encrypt("c2VjcmV0")));

        migration.upgrade();

        verify(clusterConfigService, never()).writeIfAbsent(any());
    }
}
