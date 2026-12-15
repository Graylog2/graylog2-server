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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * A key algorithm: a key family plus its parameter (RSA with a size, ECDSA with a curve, Ed25519).
 * <p>
 * Three algorithms take part in issuing a certificate and they are independent of each other: the subject's key
 * algorithm, the issuer's key algorithm, and the signature scheme. The signature scheme always follows from the
 * issuer's key, see {@link #signatureAlgorithm()}.
 * <p>
 * This interface must not declare default methods. The constants below refer to the implementing types, and a
 * default method would make the JVM initialize this interface while one of those types is still initializing.
 */
public sealed interface Algorithm permits Rsa, Ecdsa, EdDsa {
    Algorithm ED25519 = EdDsa.ED25519;
    Algorithm RSA_3072 = new Rsa(3072);
    Algorithm RSA_4096 = new Rsa(4096);
    Algorithm ECDSA_P256 = Ecdsa.P256;
    Algorithm ECDSA_P384 = Ecdsa.P384;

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
        final Matcher rsa = Pattern.compile("RSA-(\\d{4,5})").matcher(id);
        if (rsa.matches()) {
            return Optional.of(new Rsa(Integer.parseInt(rsa.group(1))));
        }
        return Optional.empty();
    }
}
