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
package org.graylog.collectors;

import org.bouncycastle.jce.provider.BouncyCastleProvider;

import java.security.Security;

/**
 * JVM-wide settings the collector ingest endpoint relies on. The server applies them at startup
 * ({@link org.graylog2.bootstrap.CmdLineTool}); tests that create the endpoint without it call {@link #apply()}.
 */
public final class CollectorTlsTestJvm {
    private CollectorTlsTestJvm() {
    }

    /**
     * Registers the BouncyCastle provider and enables delegated handshake tasks, unless the property is set
     * explicitly.
     */
    public static void apply() {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
        if (System.getProperty(CollectorTLSUtils.DELEGATED_TASKS_PROPERTY) == null) {
            System.setProperty(CollectorTLSUtils.DELEGATED_TASKS_PROPERTY, "true");
        }
    }
}
