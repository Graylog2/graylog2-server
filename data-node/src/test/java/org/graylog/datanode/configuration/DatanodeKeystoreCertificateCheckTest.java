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
package org.graylog.datanode.configuration;

import com.google.common.eventbus.EventBus;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.pkcs.PKCS10CertificationRequest;
import org.graylog.datanode.DatanodeTestUtils;
import org.graylog.security.certutil.DataNodeProfiles;
import org.graylog.security.certutil.cert.CertificateChain;
import org.graylog.security.pki.CertificateIssuer;
import org.graylog.security.pki.Csrs;
import org.graylog.security.pki.GeneratedCertificate;
import org.graylog.security.pki.IssuanceRequest;
import org.graylog.security.pki.SubjectName;
import org.graylog.security.pki.VerifiedCsr;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.StringWriter;
import java.nio.file.Path;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A Data Node stores a received certificate only if it fits the node's key and the CA delivered with it signed it.
 */
class DatanodeKeystoreCertificateCheckTest {
    private static final CertificateIssuer ISSUER = new CertificateIssuer(Clock.systemUTC());
    private static final Duration LIFETIME = Duration.ofDays(30);

    private static GeneratedCertificate ca;
    private static GeneratedCertificate otherCa;

    @TempDir
    Path tempDir;

    private DatanodeKeystore datanodeKeystore;

    @BeforeAll
    static void createCas() {
        ca = ISSUER.createRootCa(DataNodeProfiles.ca(Duration.ofDays(365)), SubjectName.cn("Graylog CA"));
        otherCa = ISSUER.createRootCa(DataNodeProfiles.ca(Duration.ofDays(365)), SubjectName.cn("Graylog CA"));
    }

    @BeforeEach
    void setUp() throws Exception {
        datanodeKeystore = new DatanodeKeystore(DatanodeTestUtils.tempDirectories(tempDir), "foobar", new EventBus());
        datanodeKeystore.initWithSelfSignedCertificate();
    }

    @Test
    void acceptsCertificateForOwnKeySignedByDeliveredCa() throws Exception {
        final X509Certificate certificate = sign(ca, datanodeKeystore);

        datanodeKeystore.replaceCertificatesInKeystore(new CertificateChain(certificate, List.of(ca.certificate())));

        assertThat(datanodeKeystore.hasSignedCertificate()).isTrue();
        assertThat(datanodeKeystore.getCertificateSerialNumber()).isEqualTo(certificate.getSerialNumber());
    }

    @Test
    void rejectsCertificateIssuedForAnotherKey(@TempDir Path otherDir) throws Exception {
        final DatanodeKeystore otherNode = new DatanodeKeystore(DatanodeTestUtils.tempDirectories(otherDir), "foobar", new EventBus());
        otherNode.initWithSelfSignedCertificate();
        final X509Certificate certificate = sign(ca, otherNode);

        assertThatThrownBy(() -> datanodeKeystore.replaceCertificatesInKeystore(
                new CertificateChain(certificate, List.of(ca.certificate()))))
                .isInstanceOf(DatanodeKeystoreException.class)
                .hasMessageContaining("not issued for this data node's key");
        assertThat(datanodeKeystore.hasSignedCertificate()).isFalse();
    }

    @Test
    void rejectsCertificateNotSignedByDeliveredCa() throws Exception {
        // Same subject as the real CA, so only the signature tells them apart.
        final X509Certificate certificate = sign(ca, datanodeKeystore);

        assertThatThrownBy(() -> datanodeKeystore.replaceCertificatesInKeystore(
                new CertificateChain(certificate, List.of(otherCa.certificate()))))
                .isInstanceOf(DatanodeKeystoreException.class)
                .hasMessageContaining("does not lead to a trusted CA");
        assertThat(datanodeKeystore.hasSignedCertificate()).isFalse();
    }

    @Test
    void rejectsCertificateWithoutCaCertificate() throws Exception {
        final X509Certificate certificate = sign(ca, datanodeKeystore);

        assertThatThrownBy(() -> datanodeKeystore.replaceCertificatesInKeystore(
                new CertificateChain(certificate, List.of())))
                .isInstanceOf(DatanodeKeystoreException.class)
                .hasMessageContaining("without the certificate of its CA");
        assertThat(datanodeKeystore.hasSignedCertificate()).isFalse();
    }

    private static X509Certificate sign(GeneratedCertificate issuingCa, DatanodeKeystore node) throws Exception {
        final PKCS10CertificationRequest request = node.createCertificateSigningRequest("dn-1.example.org", List.of());
        final StringWriter pem = new StringWriter();
        try (JcaPEMWriter writer = new JcaPEMWriter(pem)) {
            writer.writeObject(request);
        }
        final VerifiedCsr csr = Csrs.parse(pem.toString());
        return ISSUER.issue(DataNodeProfiles.NODE, issuingCa.asIssuer(), csr,
                IssuanceRequest.of(csr.requestedSans(), LIFETIME));
    }
}
