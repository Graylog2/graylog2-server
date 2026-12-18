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
import java.util.Optional;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Certificates as they come out of a PEM bundle or a PKCS#12 keystore.
 *
 * @param chain      the certificates in chain order: the leaf or lowest CA first, each followed by its issuer
 * @param privateKey the key that belongs to the first certificate, if the bundle held one
 */
public record CertificateBundle(List<X509Certificate> chain, Optional<PrivateKey> privateKey) {
    public CertificateBundle {
        chain = List.copyOf(chain);
        if (chain.isEmpty()) {
            throw new IllegalArgumentException("A certificate bundle needs at least one certificate");
        }
    }

    public X509Certificate first() {
        return chain.getFirst();
    }

    @Override
    public String toString() {
        return f("CertificateBundle[first=%s, certificates=%d, privateKey=%s]",
                first().getSubjectX500Principal().getName(), chain.size(), privateKey.isPresent() ? "<hidden>" : "none");
    }
}
