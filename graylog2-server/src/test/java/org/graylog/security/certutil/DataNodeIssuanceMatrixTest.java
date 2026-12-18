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
import org.graylog.security.pki.Algorithms;
import org.graylog.security.pki.CaProfile;
import org.graylog.security.pki.CertificateIssuer;
import org.graylog.security.pki.ChainValidationException;
import org.graylog.security.pki.ChainValidator;
import org.graylog.security.pki.Csrs;
import org.graylog.security.pki.GeneratedCertificate;
import org.graylog.security.pki.IssuanceRejectedException;
import org.graylog.security.pki.IssuanceRequest;
import org.graylog.security.pki.Issuer;
import org.graylog.security.pki.KeyUtils;
import org.graylog.security.pki.San;
import org.graylog.security.pki.SubjectName;
import org.graylog.security.pki.VerifiedCsr;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Issues every Data Node certificate profile under every kind of CA key a Data Node CA may have, and checks
 * each result the way a TLS peer would: by building a PKIX path to the CA.
 */
class DataNodeIssuanceMatrixTest {
    private static final String SERVER_AUTH = "1.3.6.1.5.5.7.3.1";
    private static final String CLIENT_AUTH = "1.3.6.1.5.5.7.3.2";
    private static final Duration LIFETIME = Duration.ofDays(30);
    private static final List<San> SANS = List.of(San.dns("dn-1.example.org"), San.ip("10.0.0.5"));
    private static final CertificateIssuer ISSUER = new CertificateIssuer(Clock.systemUTC());

    private static final List<Algorithm> CA_KEYS = List.of(Algorithms.RSA_4096, Algorithms.RSA_3072, Algorithms.ECDSA_P384);
    private static final List<Algorithm> ALLOWED_NODE_KEYS = List.of(Algorithms.RSA_3072, Algorithms.RSA_4096, Algorithms.ECDSA_P384);

    private static final Map<Algorithm, GeneratedCertificate> CAS = new LinkedHashMap<>();
    private static final Map<Algorithm, KeyPair> NODE_KEYS = new LinkedHashMap<>();
    private static GeneratedCertificate unrelatedCa;

    @BeforeAll
    static void createCasAndKeys() throws Exception {
        for (final Algorithm algorithm : CA_KEYS) {
            // Same subject for all, so only the key tells one CA from another.
            CAS.put(algorithm, ISSUER.createRootCa(CaProfile.withPathLength(algorithm, 0, Duration.ofDays(365)), SubjectName.cn("Graylog CA")));
        }
        unrelatedCa = ISSUER.createRootCa(CaProfile.withPathLength(Algorithms.ECDSA_P384, 0, Duration.ofDays(365)), SubjectName.cn("Graylog CA"));
        for (final Algorithm algorithm : ALLOWED_NODE_KEYS) {
            NODE_KEYS.put(algorithm, KeyUtils.generateKeyPair(algorithm));
        }
    }

    static Stream<Arguments> caAndNodeKeys() {
        return CA_KEYS.stream().flatMap(ca -> ALLOWED_NODE_KEYS.stream().map(node -> Arguments.of(ca, node)));
    }

    static Stream<Algorithm> caKeys() {
        return CA_KEYS.stream();
    }

    @ParameterizedTest(name = "{0} CA signs a node certificate for a {1} key")
    @MethodSource("caAndNodeKeys")
    void nodeCertificateValidatesForEveryAllowedKey(Algorithm caKey, Algorithm nodeKey) throws Exception {
        final GeneratedCertificate ca = CAS.get(caKey);
        final VerifiedCsr csr = csr(NODE_KEYS.get(nodeKey));

        final X509Certificate certificate = ISSUER.issue(DataNodeProfiles.NODE, ca.asIssuer(), csr, IssuanceRequest.of(SANS, LIFETIME));

        assertThat(Algorithm.of(certificate.getPublicKey())).isEqualTo(nodeKey);
        assertThat(certificate.getExtendedKeyUsage()).containsExactlyInAnyOrder(SERVER_AUTH, CLIENT_AUTH);
        assertEndEntityOf(certificate, ca);
    }

    @ParameterizedTest(name = "{0} CA refuses node keys outside the allow-list")
    @MethodSource("caKeys")
    void nodeProfileRefusesOtherKeysUnderEveryCa(Algorithm caKey) throws Exception {
        final Issuer issuer = CAS.get(caKey).asIssuer();
        final KeyPairGenerator rsa2048 = KeyPairGenerator.getInstance("RSA");
        rsa2048.initialize(2048);

        for (final KeyPair keyPair : List.of(rsa2048.generateKeyPair(),
                KeyUtils.generateKeyPair(Algorithms.ECDSA_P256),
                KeyUtils.generateKeyPair(Algorithms.ED25519))) {
            final VerifiedCsr csr = csr(keyPair);
            assertThatThrownBy(() -> ISSUER.issue(DataNodeProfiles.NODE, issuer, csr, IssuanceRequest.of(SANS, LIFETIME)))
                    .as(f("node key %s", Algorithm.of(keyPair.getPublic()).id()))
                    .isInstanceOf(IssuanceRejectedException.class);
        }
    }

    @ParameterizedTest(name = "{0} CA issues the client and keystore profiles")
    @MethodSource("caKeys")
    void generatedKeyProfilesValidateUnderEveryCa(Algorithm caKey) throws Exception {
        final GeneratedCertificate ca = CAS.get(caKey);

        final GeneratedCertificate restClient = ISSUER.issue(DataNodeProfiles.REST_CLIENT, ca.asIssuer(),
                IssuanceRequest.of(SubjectName.cn("reader"), LIFETIME));
        assertThat(Algorithm.of(restClient.certificate().getPublicKey())).isEqualTo(Algorithms.RSA_4096);
        assertThat(restClient.certificate().getExtendedKeyUsage()).containsExactly(CLIENT_AUTH);
        assertThat(restClient.certificate().getSubjectAlternativeNames()).isNull();
        assertEndEntityOf(restClient.certificate(), ca);

        final GeneratedCertificate admin = ISSUER.issue(DataNodeProfiles.OPENSEARCH_ADMIN, ca.asIssuer(),
                IssuanceRequest.of(DataNodeProfiles.OPENSEARCH_ADMIN_LIFETIME));
        assertThat(Algorithm.of(admin.certificate().getPublicKey())).isEqualTo(Algorithms.ECDSA_P384);
        assertThat(admin.certificate().getExtendedKeyUsage()).containsExactly(CLIENT_AUTH);
        assertEndEntityOf(admin.certificate(), ca);

        final GeneratedCertificate cliNode = ISSUER.issue(CertutilSupport.NODE_KEYSTORE, ca.asIssuer(),
                IssuanceRequest.of(SubjectName.cn("dn-1.example.org"), SANS, LIFETIME));
        assertThat(cliNode.certificate().getExtendedKeyUsage()).containsExactlyInAnyOrder(SERVER_AUTH, CLIENT_AUTH);
        assertEndEntityOf(cliNode.certificate(), ca);
    }

    @ParameterizedTest(name = "{0} CA refuses requests outside the profiles")
    @MethodSource("caKeys")
    void profilesRefuseReservedNamesAndLifetimesUnderEveryCa(Algorithm caKey) throws Exception {
        final Issuer issuer = CAS.get(caKey).asIssuer();
        final KeyPair nodeKey = NODE_KEYS.get(Algorithms.ECDSA_P384);

        final VerifiedCsr adminCsr = VerifiedCsr.of(Csrs.create(nodeKey, SubjectName.cn("graylog-admin"), SANS));
        assertThatThrownBy(() -> ISSUER.issue(DataNodeProfiles.NODE, issuer, adminCsr, IssuanceRequest.of(SANS, LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class);
        assertThatThrownBy(() -> ISSUER.issue(DataNodeProfiles.NODE, issuer, csr(nodeKey), IssuanceRequest.of(SANS, Duration.ofDays(6 * 365))))
                .isInstanceOf(IssuanceRejectedException.class);
        assertThatThrownBy(() -> ISSUER.issue(DataNodeProfiles.REST_CLIENT, issuer, IssuanceRequest.of(SubjectName.cn("graylog-admin"), LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class);
        assertThatThrownBy(() -> ISSUER.issue(DataNodeProfiles.OPENSEARCH_ADMIN, issuer, IssuanceRequest.of(Duration.ofHours(1))))
                .isInstanceOf(IssuanceRejectedException.class);
        assertThatThrownBy(() -> ISSUER.issue(CertutilSupport.NODE_KEYSTORE, issuer,
                IssuanceRequest.of(SubjectName.cn("graylog-admin"), SANS, LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class);
    }

    @Test
    void certificateIsOnlyValidWithinItsLifetime() throws Exception {
        final GeneratedCertificate ca = CAS.get(Algorithms.ECDSA_P384);
        final X509Certificate certificate = ISSUER.issue(DataNodeProfiles.NODE, ca.asIssuer(),
                csr(NODE_KEYS.get(Algorithms.ECDSA_P384)), IssuanceRequest.of(SANS, LIFETIME));
        final Instant now = Instant.now();

        assertThatThrownBy(() -> validate(certificate, ca, now.minus(Duration.ofDays(1))))
                .isInstanceOf(ChainValidationException.class);
        assertThatThrownBy(() -> validate(certificate, ca, now.plus(LIFETIME).plus(Duration.ofDays(1))))
                .isInstanceOf(ChainValidationException.class);
    }

    @Test
    void placeholderLeadsToNoCa() {
        final GeneratedCertificate placeholder = ISSUER.selfSigned(DataNodeProfiles.PLACEHOLDER,
                IssuanceRequest.of(DataNodeProfiles.PLACEHOLDER_LIFETIME));

        for (final GeneratedCertificate ca : CAS.values()) {
            assertThatThrownBy(() -> validate(placeholder.certificate(), ca, Instant.now()))
                    .isInstanceOf(ChainValidationException.class);
        }
    }

    @Test
    void issuedCertificateCannotSignFurtherCertificates() throws Exception {
        final GeneratedCertificate ca = CAS.get(Algorithms.ECDSA_P384);
        final GeneratedCertificate restClient = ISSUER.issue(DataNodeProfiles.REST_CLIENT, ca.asIssuer(),
                IssuanceRequest.of(SubjectName.cn("reader"), LIFETIME));

        assertThatThrownBy(restClient::asIssuer).isInstanceOf(IllegalArgumentException.class);
    }

    private static void assertEndEntityOf(X509Certificate certificate, GeneratedCertificate ca) throws Exception {
        assertThat(certificate.getBasicConstraints()).isEqualTo(-1);
        assertThat(certificate.getIssuerX500Principal()).isEqualTo(ca.certificate().getSubjectX500Principal());
        certificate.verify(ca.certificate().getPublicKey());

        assertThatCode(() -> validate(certificate, ca, Instant.now())).doesNotThrowAnyException();
        // The other CAs have the same subject, so a path to them can only fail on the signature.
        for (final GeneratedCertificate other : CAS.values()) {
            if (other != ca) {
                assertThatThrownBy(() -> validate(certificate, other, Instant.now())).isInstanceOf(ChainValidationException.class);
            }
        }
        assertThatThrownBy(() -> validate(certificate, unrelatedCa, Instant.now())).isInstanceOf(ChainValidationException.class);
    }

    private static void validate(X509Certificate certificate, GeneratedCertificate ca, Instant at) {
        ChainValidator.validatePath(certificate, List.of(), Set.of(ca.certificate()), at);
    }

    private static VerifiedCsr csr(KeyPair keyPair) throws Exception {
        return VerifiedCsr.of(Csrs.create(keyPair, SubjectName.cn("dn-1.example.org"), SANS));
    }
}
