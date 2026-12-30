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

import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * A CA that can sign: its certificate, its private key, and the certificates above it, nearest first.
 * <p>
 * The certificate, the key and the chain are BouncyCastle objects when they come from this package. Hand objects
 * from elsewhere through {@link KeyUtils#toBc} first if the result is used with BouncyCastle's TLS.
 */
public record Issuer(X509Certificate certificate, PrivateKey privateKey, List<X509Certificate> chain) {
    private static final int KEY_CERT_SIGN = 5;

    public Issuer {
        Objects.requireNonNull(certificate, "certificate");
        Objects.requireNonNull(privateKey, "privateKey");
        chain = List.copyOf(chain);

        if (certificate.getBasicConstraints() < 0) {
            throw new IllegalArgumentException(f("Certificate <%s> is not a CA", certificate.getSubjectX500Principal().getName()));
        }
        final boolean[] keyUsage = certificate.getKeyUsage();
        if (keyUsage != null && !keyUsage[KEY_CERT_SIGN]) {
            throw new IllegalArgumentException(f("Certificate <%s> is not allowed to sign certificates",
                    certificate.getSubjectX500Principal().getName()));
        }
        if (!KeyUtils.matches(privateKey, certificate.getPublicKey())) {
            throw new IllegalArgumentException(f("Private key does not belong to certificate <%s>",
                    certificate.getSubjectX500Principal().getName()));
        }
    }

    /**
     * Reads a CA from a keystore entry that holds its private key and certificate chain, which is how the Data
     * Node CA is stored.
     *
     * @param password the password of the key entry
     * @throws GeneralSecurityException if the keystore cannot be read or the password is wrong
     * @throws IllegalArgumentException if the alias holds no private key with an X.509 chain, or the entry is not
     *                                  a usable CA
     */
    public static Issuer fromKeyStore(KeyStore keyStore, String alias, char[] password) throws GeneralSecurityException {
        if (!(keyStore.getKey(alias, password) instanceof PrivateKey privateKey)) {
            throw new IllegalArgumentException(f("Keystore holds no private key under alias <%s>", alias));
        }
        final Certificate[] chain = keyStore.getCertificateChain(alias);
        if (chain == null || chain.length == 0) {
            throw new IllegalArgumentException(f("Keystore holds no certificate chain under alias <%s>", alias));
        }
        final List<X509Certificate> certificates = new ArrayList<>(chain.length);
        for (final Certificate certificate : chain) {
            if (!(certificate instanceof X509Certificate x509)) {
                throw new IllegalArgumentException(f("Keystore holds a certificate that is not X.509 under alias <%s>", alias));
            }
            certificates.add(KeyUtils.toBc(x509));
        }
        return new Issuer(certificates.getFirst(), KeyUtils.toBc(privateKey), certificates.subList(1, certificates.size()));
    }

    /**
     * @return the algorithm of this CA's key. It decides the signature scheme of everything the CA signs.
     */
    public Algorithm algorithm() {
        return Algorithm.of(certificate.getPublicKey());
    }

    /**
     * @return the chain to hand out with a certificate this CA issued: this CA's certificate, then the ones above
     */
    public List<X509Certificate> chainIncludingSelf() {
        final List<X509Certificate> result = new ArrayList<>(chain.size() + 1);
        result.add(certificate);
        result.addAll(chain);
        return List.copyOf(result);
    }

    @Override
    public String toString() {
        return f("Issuer[subject=%s, privateKey=<hidden>]", certificate.getSubjectX500Principal().getName());
    }
}
