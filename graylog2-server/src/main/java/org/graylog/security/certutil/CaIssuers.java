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
package org.graylog.security.certutil;

import org.graylog.security.pki.Algorithm;
import org.graylog.security.pki.Issuer;

import java.security.GeneralSecurityException;
import java.security.Key;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import java.util.List;

import static org.graylog.security.certutil.CertConstants.CA_KEY_ALIAS;
import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Turns the Data Node CA, as it is stored in a PKCS#12 keystore under the alias {@code ca}, into an
 * {@link Issuer} the PKI core can sign with.
 */
final class CaIssuers {
    private CaIssuers() {
    }

    /**
     * @param keyPassword the password of the key entry
     * @throws CaKeystoreException if the keystore holds no usable CA under the alias {@code ca}
     */
    static Issuer fromKeystore(KeyStore keyStore, char[] keyPassword) {
        final Key key;
        final Certificate[] chain;
        try {
            key = keyStore.getKey(CA_KEY_ALIAS, keyPassword);
            chain = keyStore.getCertificateChain(CA_KEY_ALIAS);
        } catch (GeneralSecurityException e) {
            throw new CaKeystoreException(e);
        }
        if (!(key instanceof PrivateKey privateKey) || chain == null || chain.length == 0) {
            throw new CaKeystoreException(f("The CA keystore has no private key with a certificate under the alias '%s'", CA_KEY_ALIAS));
        }
        final List<X509Certificate> certificates = Arrays.stream(chain).map(CaIssuers::asX509).toList();
        final X509Certificate caCertificate = certificates.getFirst();
        try {
            // A CA stored by an earlier version keeps working whatever its key size. An algorithm the core
            // cannot sign with gets its own message here, the key check below would only report a mismatch.
            Algorithm.of(caCertificate.getPublicKey());
        } catch (IllegalArgumentException e) {
            throw new CaKeystoreException(f("The CA certificate <%s> cannot be used for signing: %s",
                    caCertificate.getSubjectX500Principal().getName(), e.getMessage()));
        }
        try {
            return new Issuer(caCertificate, privateKey, certificates.subList(1, certificates.size()));
        } catch (IllegalArgumentException e) {
            throw new CaKeystoreException(f("The stored CA cannot be used for signing: %s", e.getMessage()));
        }
    }

    private static X509Certificate asX509(Certificate certificate) {
        if (certificate instanceof X509Certificate x509) {
            return x509;
        }
        throw new CaKeystoreException(f("The CA keystore holds a certificate of the unsupported type %s", certificate.getType()));
    }
}
