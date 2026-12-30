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

import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.List;
import java.util.Objects;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * A certificate whose key the core generated, with the certificates above it, nearest first.
 */
public record GeneratedCertificate(X509Certificate certificate, PrivateKey privateKey, List<X509Certificate> chain) {
    public GeneratedCertificate {
        Objects.requireNonNull(certificate, "certificate");
        Objects.requireNonNull(privateKey, "privateKey");
        chain = List.copyOf(chain);
    }

    /**
     * @return this certificate as an issuer
     * @throws IllegalArgumentException if this certificate is not a CA
     */
    public Issuer asIssuer() {
        return new Issuer(certificate, privateKey, chain);
    }

    @Override
    public String toString() {
        return f("GeneratedCertificate[subject=%s, privateKey=<hidden>]", certificate.getSubjectX500Principal().getName());
    }
}
