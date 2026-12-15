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
package org.graylog.security.pki;

import java.security.KeyPair;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shared fixtures for the PKI core tests. Key pairs and CAs are cached per algorithm, because generating RSA keys
 * is slow.
 */
final class PkiTestSupport {
    static final Instant NOW = Instant.parse("2026-06-01T12:00:00Z");
    static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    static final Duration CA_VALIDITY = Duration.ofDays(3650);

    private static final Map<Algorithm, KeyPair> KEY_PAIRS = new ConcurrentHashMap<>();
    private static final Map<Algorithm, GeneratedCertificate> ROOTS = new ConcurrentHashMap<>();

    private PkiTestSupport() {
    }

    static KeyPair keyPair(Algorithm algorithm) {
        return KEY_PAIRS.computeIfAbsent(algorithm, a -> {
            try {
                return KeyUtils.generateKeyPair(a);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
    }

    /**
     * A root CA with a key of the given algorithm, created at {@link #NOW}.
     */
    static GeneratedCertificate root(Algorithm algorithm) {
        return ROOTS.computeIfAbsent(algorithm, a -> new CertificateIssuer(CLOCK)
                .createRootCa(CaProfile.unlimited(a, CA_VALIDITY), SubjectName.cn(a.id() + " Root").o("Graylog")));
    }
}
