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

import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.pkcs.PKCS10CertificationRequest;
import org.graylog.security.pki.Algorithm;
import org.graylog.security.pki.AllowedKeys;
import org.graylog.security.pki.CaProfile;
import org.graylog.security.pki.CertificateIssuer;
import org.graylog.security.pki.Csrs;
import org.graylog.security.pki.GeneratedCertificate;
import org.graylog.security.pki.IssuanceProfile;
import org.graylog.security.pki.IssuanceRequest;
import org.graylog.security.pki.Issuer;
import org.graylog.security.pki.San;
import org.graylog.security.pki.SanPolicy;
import org.graylog.security.pki.SubjectName;
import org.graylog.security.pki.SubjectPolicy;
import org.graylog.security.pki.Usage;
import org.graylog.security.pki.VerifiedCsr;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/**
 * Certificates for tests that need some certificate, CA or chain to work with and do not care how it was
 * issued. Keys are ECDSA P-384 unless a method says otherwise, because they are quick to generate.
 */
public final class TestCertificates {
    private static final CertificateIssuer ISSUER = new CertificateIssuer(Clock.systemUTC());
    private static final Duration MIN_LIFETIME = Duration.ofNanos(1);
    private static final Duration MAX_LIFETIME = Duration.ofDays(200 * 365);

    private static final IssuanceProfile FROM_CSR = IssuanceProfile.builder("test-from-csr")
            .subjectKeys(AllowedKeys.rsaAtLeast(1024).or(AllowedKeys.of(Algorithm.ECDSA_P256, Algorithm.ECDSA_P384)))
            .usage(Usage.TLS_SERVER_AND_CLIENT)
            .subject(SubjectPolicy.fromCsr())
            .sans(SanPolicy.FROM_REQUEST)
            .lifetime(MIN_LIFETIME, MAX_LIFETIME)
            .build();

    private TestCertificates() {
    }

    private static IssuanceProfile endEntity(Algorithm key, IssuanceRequest request) {
        return IssuanceProfile.builder("test-end-entity")
                .generatedKey(key)
                .usage(Usage.TLS_SERVER_AND_CLIENT)
                .subject(SubjectPolicy.fromRequest())
                .sans(request.sans().isEmpty() ? SanPolicy.NONE : SanPolicy.FROM_REQUEST)
                .lifetime(MIN_LIFETIME, MAX_LIFETIME)
                .build();
    }

    /**
     * A self-signed root CA without a path length limit.
     */
    public static KeyPair ca(String commonName, Duration validity) {
        return ca(commonName, validity, Algorithm.ECDSA_P384);
    }

    public static KeyPair ca(String commonName, Duration validity, Algorithm key) {
        return toKeyPair(ISSUER.createRootCa(CaProfile.unlimited(key, validity), SubjectName.cn(commonName)));
    }

    /**
     * A CA signed by another CA.
     */
    public static KeyPair intermediateCa(String commonName, KeyPair issuer, Duration validity) {
        return intermediateCa(commonName, issuer, validity, Algorithm.ECDSA_P384);
    }

    public static KeyPair intermediateCa(String commonName, KeyPair issuer, Duration validity, Algorithm key) {
        return toKeyPair(ISSUER.createIntermediateCa(CaProfile.unlimited(key, validity),
                issuer(issuer), SubjectName.cn(commonName)));
    }

    /**
     * An end-entity certificate with a new key, signed by the given CA.
     */
    public static KeyPair signed(String commonName, KeyPair issuer, Duration validity, String... dnsNames) {
        final IssuanceRequest request = request(commonName, validity, dnsNames);
        return toKeyPair(ISSUER.issue(endEntity(Algorithm.ECDSA_P384, request), issuer(issuer), request));
    }

    /**
     * A self-signed end-entity certificate, which is no CA.
     */
    public static KeyPair selfSigned(String commonName, Duration validity, String... dnsNames) {
        final IssuanceRequest request = request(commonName, validity, dnsNames);
        return toKeyPair(ISSUER.selfSigned(endEntity(Algorithm.ECDSA_P384, request), request));
    }

    /**
     * Like {@link #selfSigned}, with an RSA key for tests whose subject only works with RSA.
     */
    public static KeyPair selfSignedRsa(String commonName, Duration validity) {
        final IssuanceRequest request = request(commonName, validity);
        return toKeyPair(ISSUER.selfSigned(endEntity(Algorithm.RSA_3072, request), request));
    }

    /**
     * A certificate signing request for the key of the given certificate, as a Data Node sends it.
     */
    public static PKCS10CertificationRequest csr(KeyPair keyPair, String hostname, List<String> altNames) {
        final List<San> sans = CertutilSupport.toSans(Stream.concat(
                Stream.of(hostname), altNames.stream()).toList());
        final String pem = Csrs.create(new java.security.KeyPair(keyPair.certificate().getPublicKey(), keyPair.privateKey()),
                SubjectName.cn(hostname), sans);
        try (PEMParser parser = new PEMParser(new StringReader(pem))) {
            return (PKCS10CertificationRequest) parser.readObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Signs a CSR with the subject and the subject alternative names it asks for.
     *
     * @param lifetime may be as short as a nanosecond, for a certificate that has expired by the time it is used
     */
    public static X509Certificate signCsr(KeyPair ca, PKCS10CertificationRequest request, Duration lifetime) {
        final StringWriter pem = new StringWriter();
        try (JcaPEMWriter writer = new JcaPEMWriter(pem)) {
            writer.writeObject(request);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        final VerifiedCsr csr;
        try {
            csr = Csrs.parse(pem.toString());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (CertificateException e) {
            throw new IllegalArgumentException(e);
        }
        return ISSUER.issue(FROM_CSR, issuer(ca), csr, IssuanceRequest.of(csr.requestedSans(), lifetime));
    }

    private static IssuanceRequest request(String commonName, Duration validity, String... dnsNames) {
        return IssuanceRequest.of(SubjectName.cn(commonName), CertutilSupport.toSans(Arrays.asList(dnsNames)), validity);
    }

    private static Issuer issuer(KeyPair ca) {
        return new Issuer(ca.certificate(), ca.privateKey(), List.of());
    }

    private static KeyPair toKeyPair(GeneratedCertificate generated) {
        return new KeyPair(generated.privateKey(), generated.certificate().getPublicKey(), generated.certificate());
    }
}
