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

import com.google.common.hash.HashFunction;
import com.google.common.hash.Hashing;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.graylog2.plugin.cluster.ClusterConfigService;
import org.graylog2.security.encryption.EncryptedValueService;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.function.Supplier;

/**
 * Derives the MCP OAuth keys from the {@link McpOAuthSecret} that {@link V20261214120000_GenerateMcpOAuthSecret} creates.
 */
@Singleton
public class McpOAuthKeys {
    private final Supplier<byte[]> secret;
    private volatile byte[] loadedSecret;

    @Inject
    public McpOAuthKeys(ClusterConfigService clusterConfigService, EncryptedValueService encryptedValueService) {
        this(() -> {
            final McpOAuthSecret config = clusterConfigService.get(McpOAuthSecret.class);
            if (config == null) {
                throw new IllegalStateException("The MCP OAuth secret has not been created yet");
            }
            return Base64.getDecoder().decode(encryptedValueService.decrypt(config.secret()));
        });
    }

    McpOAuthKeys(Supplier<byte[]> secret) {
        this.secret = secret;
    }

    /**
     * @return an HMAC function keyed with a key derived from the secret for the given purpose
     */
    public HashFunction hmac(String label) {
        return Hashing.hmacSha256(Hashing.hmacSha256(secret()).hashString(label, StandardCharsets.UTF_8).asBytes());
    }

    // Not loaded eagerly: only the leader creates the secret, possibly after this node started
    private byte[] secret() {
        if (loadedSecret == null) {
            loadedSecret = secret.get();
        }
        return loadedSecret;
    }
}
