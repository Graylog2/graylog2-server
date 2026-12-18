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
import org.graylog.security.pki.CertificateIssuer;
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
import org.junit.jupiter.params.provider.ValueSource;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DataNodeProfilesTest {
    private static final String SERVER_AUTH = "1.3.6.1.5.5.7.3.1";
    private static final String CLIENT_AUTH = "1.3.6.1.5.5.7.3.2";
    private static final Duration LIFETIME = Duration.ofDays(30);
    private static final List<San> SANS = List.of(San.dns("dn-1.example.org"), San.ip("10.0.0.5"));

    private static final CertificateIssuer ISSUER = new CertificateIssuer(Clock.systemUTC());

    private static GeneratedCertificate ca;

    @BeforeAll
    static void createCa() {
        ca = ISSUER.createRootCa(DataNodeProfiles.ca(Duration.ofDays(3650)), SubjectName.cn("Graylog CA"));
    }

    @Test
    void caIsRsa4096AndSignsEndEntitiesOnly() {
        assertThat(Algorithm.of(ca.certificate().getPublicKey())).isEqualTo(Algorithms.RSA_4096);
        assertThat(ca.certificate().getBasicConstraints()).isEqualTo(0);
    }

    @Test
    void nodeCertificateKeepsCsrSubjectAndServesBothDirections() throws Exception {
        final KeyPair nodeKey = KeyUtils.generateKeyPair(Algorithms.ECDSA_P384);
        final VerifiedCsr csr = csr(nodeKey, "dn-1.example.org");

        final X509Certificate certificate = ISSUER.issue(DataNodeProfiles.NODE, issuer(), csr, IssuanceRequest.of(SANS, LIFETIME));

        assertThat(certificate.getSubjectX500Principal()).isEqualTo(csr.subject().toPrincipal());
        assertThat(certificate.getExtendedKeyUsage()).containsExactlyInAnyOrder(SERVER_AUTH, CLIENT_AUTH);
        assertThat(certificate.getSubjectAlternativeNames()).hasSize(2);
        assertThat(certificate.getBasicConstraints()).isEqualTo(-1);
        ChainValidator.validatePath(certificate, List.of(), Set.of(ca.certificate()), Instant.now());
    }

    @Test
    void nodeProfileAcceptsRsa3072() throws Exception {
        final VerifiedCsr csr = csr(KeyUtils.generateKeyPair(Algorithms.RSA_3072), "dn-1.example.org");

        final X509Certificate certificate = ISSUER.issue(DataNodeProfiles.NODE, issuer(), csr, IssuanceRequest.of(SANS, LIFETIME));

        assertThat(Algorithm.of(certificate.getPublicKey())).isEqualTo(Algorithms.RSA_3072);
    }

    @Test
    void nodeProfileRejectsWeakAndUnlistedKeys() throws Exception {
        final KeyPairGenerator rsa = KeyPairGenerator.getInstance("RSA");
        rsa.initialize(2048);
        final VerifiedCsr rsa2048 = csr(rsa.generateKeyPair(), "dn-1.example.org");
        final VerifiedCsr p256 = csr(KeyUtils.generateKeyPair(Algorithms.ECDSA_P256), "dn-1.example.org");
        final VerifiedCsr ed25519 = csr(KeyUtils.generateKeyPair(Algorithms.ED25519), "dn-1.example.org");

        for (final VerifiedCsr csr : List.of(rsa2048, p256, ed25519)) {
            assertThatThrownBy(() -> ISSUER.issue(DataNodeProfiles.NODE, issuer(), csr, IssuanceRequest.of(SANS, LIFETIME)))
                    .isInstanceOf(IssuanceRejectedException.class)
                    .hasMessageContaining("datanode-node");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"graylog-admin", "Graylog-Admin", " graylog-admin "})
    void nodeAndClientProfilesRefuseTheAdminName(String name) throws Exception {
        final VerifiedCsr csr = csr(KeyUtils.generateKeyPair(Algorithms.ECDSA_P384), name);

        assertThatThrownBy(() -> ISSUER.issue(DataNodeProfiles.NODE, issuer(), csr, IssuanceRequest.of(SANS, LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("reserved name");
        assertThatThrownBy(() -> ISSUER.issue(DataNodeProfiles.REST_CLIENT, issuer(), IssuanceRequest.of(SubjectName.cn(name), LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class)
                .hasMessageContaining("reserved name");
    }

    @Test
    void nodeProfileNeedsSans() throws Exception {
        final VerifiedCsr csr = csr(KeyUtils.generateKeyPair(Algorithms.ECDSA_P384), "dn-1.example.org");

        assertThatThrownBy(() -> ISSUER.issue(DataNodeProfiles.NODE, issuer(), csr, IssuanceRequest.of(LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class);
    }

    @Test
    void placeholderIsSelfSignedForDatanode() throws Exception {
        final GeneratedCertificate placeholder = ISSUER.selfSigned(DataNodeProfiles.PLACEHOLDER,
                IssuanceRequest.of(DataNodeProfiles.PLACEHOLDER_LIFETIME));

        final X509Certificate certificate = placeholder.certificate();
        assertThat(certificate.getSubjectX500Principal().getName()).isEqualTo("CN=datanode");
        assertThat(certificate.getIssuerX500Principal()).isEqualTo(certificate.getSubjectX500Principal());
        assertThat(certificate.getSubjectAlternativeNames()).isNull();
        assertThat(certificate.getBasicConstraints()).isEqualTo(-1);
        assertThat(Algorithm.of(certificate.getPublicKey())).isEqualTo(Algorithms.RSA_4096);
        assertThat(Duration.between(Instant.now(), certificate.getNotAfter().toInstant()))
                .isBetween(DataNodeProfiles.PLACEHOLDER_LIFETIME.minusMinutes(1), DataNodeProfiles.PLACEHOLDER_LIFETIME);
    }

    @Test
    void restClientCertificateIsForClientAuthOnlyAndHasNoSans() throws Exception {
        final GeneratedCertificate client = ISSUER.issue(DataNodeProfiles.REST_CLIENT, issuer(),
                IssuanceRequest.of(SubjectName.cn("reporting, user"), LIFETIME));

        final X509Certificate certificate = client.certificate();
        assertThat(SubjectName.of(certificate.getSubjectX500Principal()).commonName()).contains("reporting, user");
        assertThat(certificate.getExtendedKeyUsage()).containsExactly(CLIENT_AUTH);
        assertThat(certificate.getSubjectAlternativeNames()).isNull();
        assertThat(Algorithm.of(certificate.getPublicKey())).isEqualTo(Algorithms.RSA_4096);
        ChainValidator.validatePath(certificate, List.of(), Set.of(ca.certificate()), Instant.now());
    }

    @Test
    void restClientProfileRefusesSansAndLifetimesOutOfRange() {
        assertThatThrownBy(() -> ISSUER.issue(DataNodeProfiles.REST_CLIENT, issuer(),
                IssuanceRequest.of(SubjectName.cn("user"), SANS, LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class);
        assertThatThrownBy(() -> ISSUER.issue(DataNodeProfiles.REST_CLIENT, issuer(),
                IssuanceRequest.of(SubjectName.cn("user"), Duration.ofMinutes(59))))
                .isInstanceOf(IssuanceRejectedException.class);
        assertThatThrownBy(() -> ISSUER.issue(DataNodeProfiles.REST_CLIENT, issuer(),
                IssuanceRequest.of(SubjectName.cn("user"), Duration.ofDays(5 * 365 + 1))))
                .isInstanceOf(IssuanceRejectedException.class);
    }

    @Test
    void adminCertificateIsGraylogAdminOnP384ForFifteenMinutes() throws Exception {
        final GeneratedCertificate admin = ISSUER.issue(DataNodeProfiles.OPENSEARCH_ADMIN, issuer(),
                IssuanceRequest.of(DataNodeProfiles.OPENSEARCH_ADMIN_LIFETIME));

        final X509Certificate certificate = admin.certificate();
        assertThat(certificate.getSubjectX500Principal().getName()).isEqualTo("CN=graylog-admin");
        assertThat(certificate.getExtendedKeyUsage()).containsExactly(CLIENT_AUTH);
        assertThat(certificate.getSubjectAlternativeNames()).isNull();
        assertThat(Algorithm.of(certificate.getPublicKey())).isEqualTo(Algorithms.ECDSA_P384);
        assertThat(Duration.between(Instant.now(), certificate.getNotAfter().toInstant()))
                .isBetween(Duration.ofMinutes(14), Duration.ofMinutes(15));
        ChainValidator.validatePath(certificate, List.of(), Set.of(ca.certificate()), Instant.now());
    }

    @Test
    void adminProfileTakesNoOtherSubjectOrLifetime() {
        assertThatThrownBy(() -> ISSUER.issue(DataNodeProfiles.OPENSEARCH_ADMIN, issuer(),
                IssuanceRequest.of(SubjectName.cn("someone-else"), DataNodeProfiles.OPENSEARCH_ADMIN_LIFETIME)))
                .isInstanceOf(IssuanceRejectedException.class);
        assertThatThrownBy(() -> ISSUER.issue(DataNodeProfiles.OPENSEARCH_ADMIN, issuer(), IssuanceRequest.of(Duration.ofHours(1))))
                .isInstanceOf(IssuanceRejectedException.class);
    }

    @Test
    void clampLifetimeKeepsAllowedValuesAndMovesOthersToTheNearestLimit() {
        assertThat(DataNodeProfiles.clampLifetime(DataNodeProfiles.NODE, Duration.ofDays(30))).isEqualTo(Duration.ofDays(30));
        assertThat(DataNodeProfiles.clampLifetime(DataNodeProfiles.NODE, Duration.ofDays(1))).isEqualTo(Duration.ofDays(1));
        assertThat(DataNodeProfiles.clampLifetime(DataNodeProfiles.NODE, Duration.ofHours(2))).isEqualTo(Duration.ofDays(1));
        assertThat(DataNodeProfiles.clampLifetime(DataNodeProfiles.NODE, Duration.ofDays(36500))).isEqualTo(Duration.ofDays(5 * 365));
    }

    private static Issuer issuer() {
        return ca.asIssuer();
    }

    private static VerifiedCsr csr(KeyPair keyPair, String commonName) throws Exception {
        return VerifiedCsr.of(Csrs.create(keyPair, SubjectName.cn(commonName), SANS));
    }
}
