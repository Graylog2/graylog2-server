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
import org.graylog2.migrations.Migration;
import org.graylog2.plugin.cluster.ClusterConfigService;
import org.graylog2.security.encryption.EncryptedValueService;

import java.security.SecureRandom;
import java.time.ZonedDateTime;
import java.util.Base64;

public class V20261214120000_GenerateMcpOAuthSecret extends Migration {
    private static final int SECRET_LENGTH = 64;

    private final ClusterConfigService clusterConfigService;
    private final EncryptedValueService encryptedValueService;

    @Inject
    public V20261214120000_GenerateMcpOAuthSecret(ClusterConfigService clusterConfigService, EncryptedValueService encryptedValueService) {
        this.clusterConfigService = clusterConfigService;
        this.encryptedValueService = encryptedValueService;
    }

    @Override
    public ZonedDateTime createdAt() {
        return ZonedDateTime.parse("2026-12-14T12:00:00Z");
    }

    @Override
    public void upgrade() {
        if (clusterConfigService.get(McpOAuthSecret.class) != null) {
            return;
        }
        final byte[] secret = new byte[SECRET_LENGTH];
        new SecureRandom().nextBytes(secret);
        // Not write(): nodes can run this concurrently and must not overwrite a secret another node already uses
        clusterConfigService.writeIfAbsent(new McpOAuthSecret(encryptedValueService.encrypt(Base64.getEncoder().encodeToString(secret))));
    }
}
