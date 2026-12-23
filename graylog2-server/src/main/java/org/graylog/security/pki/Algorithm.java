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

import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.edec.EdECObjectIdentifiers;
import org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers;
import org.bouncycastle.asn1.pkcs.RSAPublicKey;
import org.bouncycastle.asn1.sec.SECObjectIdentifiers;
import org.bouncycastle.asn1.x509.SubjectPublicKeyInfo;
import org.bouncycastle.asn1.x9.X962Parameters;
import org.bouncycastle.asn1.x9.X9ObjectIdentifiers;

import java.io.IOException;
import java.security.PublicKey;
import java.util.Optional;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * A key algorithm: a key family plus its parameter (RSA with a size, ECDSA with a curve, Ed25519).
 * <p>
 * Three algorithms take part in issuing a certificate and they are independent of each other: the subject's key
 * algorithm, the issuer's key algorithm, and the signature scheme. The signature scheme always follows from the
 * issuer's key, see {@link #signatureAlgorithm()}.
 * <p>
 * This interface declares no fields, so loading it never depends on its implementing types. The well-known
 * algorithms are constants of {@link Algorithms}.
 */
public sealed interface Algorithm permits Rsa, Ecdsa, EdDsa {
    /**
     * @return the stable external identifier, for APIs, UI and logs. Examples: {@code Ed25519}, {@code RSA-4096},
     * {@code ECDSA-P384}.
     */
    String id();

    /**
     * @return the JCA name of the signature scheme a key of this algorithm signs certificates and CSRs with
     */
    String signatureAlgorithm();

    /**
     * Tells whether a JCA key type name stands for keys of this algorithm's family. Providers disagree on names:
     * BouncyCastle calls an Ed25519 key {@code Ed25519}, the JDK calls it {@code EdDSA}. The name alone says
     * nothing about key size or curve.
     *
     * @param jcaName a name as returned by {@link java.security.Key#getAlgorithm()} or passed to a TLS key manager
     */
    boolean isKeyType(String jcaName);

    /**
     * Determines the algorithm of an existing public key from its encoded form, so the result does not depend on
     * which JCA provider created the key object.
     *
     * @throws IllegalArgumentException if the key's algorithm or curve is not supported
     */
    static Algorithm of(PublicKey key) {
        final SubjectPublicKeyInfo spki = SubjectPublicKeyInfo.getInstance(key.getEncoded());
        final ASN1ObjectIdentifier oid = spki.getAlgorithm().getAlgorithm();

        if (PKCSObjectIdentifiers.rsaEncryption.equals(oid)) {
            try {
                return new Rsa(RSAPublicKey.getInstance(spki.parsePublicKey()).getModulus().bitLength());
            } catch (IOException e) {
                throw new IllegalArgumentException("Unsupported key algorithm: malformed RSA public key", e);
            }
        }
        if (X9ObjectIdentifiers.id_ecPublicKey.equals(oid)) {
            final X962Parameters params = X962Parameters.getInstance(spki.getAlgorithm().getParameters());
            if (params.isNamedCurve()) {
                final ASN1ObjectIdentifier curve = ASN1ObjectIdentifier.getInstance(params.getParameters());
                if (SECObjectIdentifiers.secp256r1.equals(curve)) {
                    return Ecdsa.P256;
                }
                if (SECObjectIdentifiers.secp384r1.equals(curve)) {
                    return Ecdsa.P384;
                }
                throw new IllegalArgumentException(f("Unsupported key algorithm: EC curve %s", curve.getId()));
            }
            throw new IllegalArgumentException("Unsupported key algorithm: EC key without a named curve");
        }
        if (EdECObjectIdentifiers.id_Ed25519.equals(oid)) {
            return EdDsa.ED25519;
        }
        throw new IllegalArgumentException(f("Unsupported key algorithm: %s", key.getAlgorithm()));
    }

    /**
     * @return the algorithm with the given {@link #id()}, or empty if the identifier names none
     */
    static Optional<Algorithm> byId(String id) {
        if (id == null) {
            return Optional.empty();
        }
        for (final EdDsa algorithm : EdDsa.values()) {
            if (algorithm.id().equals(id)) {
                return Optional.of(algorithm);
            }
        }
        for (final Ecdsa algorithm : Ecdsa.values()) {
            if (algorithm.id().equals(id)) {
                return Optional.of(algorithm);
            }
        }
        return Rsa.byId(id);
    }
}
