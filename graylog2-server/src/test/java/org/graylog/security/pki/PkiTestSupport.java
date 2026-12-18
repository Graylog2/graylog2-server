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

import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x500.X500NameBuilder;
import org.bouncycastle.asn1.x500.style.BCStyle;
import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.KeyUsage;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.graylog2.shared.SuppressForbidden;

import java.math.BigInteger;
import java.security.KeyPair;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shared fixtures for the PKI core tests. Key pairs and CAs are cached per algorithm, because generating RSA keys
 * is slow.
 */
@SuppressForbidden("Builds test certificates and requests the PKI core does not issue")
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

    /**
     * A CA certificate signed by the given issuer without any of the core's checks, so tests can build chains
     * that {@link CertificateIssuer} refuses to create, such as a CA below an issuer whose path length is used up.
     */
    static GeneratedCertificate caSignedWithoutChecks(GeneratedCertificate issuer, String commonName) {
        try {
            final KeyPair keyPair = KeyUtils.generateKeyPair(Algorithms.ED25519);
            final X500Name issuerName = X500Name.getInstance(issuer.certificate().getSubjectX500Principal().getEncoded());
            final X500Name subject = new X500NameBuilder(BCStyle.INSTANCE).addRDN(BCStyle.CN, commonName).build();
            final JcaX509v3CertificateBuilder builder = new JcaX509v3CertificateBuilder(issuerName,
                    new BigInteger(127, new SecureRandom()), Date.from(NOW.minus(Duration.ofMinutes(5))),
                    Date.from(NOW.plus(Duration.ofDays(300))), subject, keyPair.getPublic());
            builder.addExtension(Extension.basicConstraints, true, new BasicConstraints(true));
            builder.addExtension(Extension.keyUsage, true, new KeyUsage(KeyUsage.keyCertSign | KeyUsage.cRLSign));
            final ContentSigner signer = new JcaContentSignerBuilder(Algorithm.of(issuer.certificate().getPublicKey()).signatureAlgorithm())
                    .setProvider(PkiProvider.name())
                    .build(issuer.privateKey());
            final X509Certificate certificate = new JcaX509CertificateConverter().getCertificate(builder.build(signer));
            final List<X509Certificate> chain = Stream.concat(Stream.of(issuer.certificate()), issuer.chain().stream()).toList();
            return new GeneratedCertificate(certificate, keyPair.getPrivate(), chain);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
