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
package org.graylog.security.certutil.csr;

import org.assertj.core.api.Assertions;
import org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.ExtensionsGenerator;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.asn1.x509.GeneralNames;
import org.bouncycastle.asn1.x509.SubjectPublicKeyInfo;
import org.bouncycastle.cert.X509v3CertificateBuilder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.pkcs.PKCS10CertificationRequest;
import org.bouncycastle.pkcs.PKCS10CertificationRequestBuilder;
import org.graylog.security.certutil.CertRequest;
import org.graylog.security.certutil.CertificateGenerator;
import org.graylog2.plugin.certificates.RenewalPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.NoSuchProviderException;
import java.security.SecureRandom;
import java.security.Security;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;

import static java.time.ZoneOffset.UTC;
import static org.assertj.core.api.Assertions.assertThat;

class CsrSignerTest {

    private static final CertificateGenerator CERTIFICATE_GENERATOR = new CertificateGenerator(1024);

    private static final X500Name subjectName = new X500Name("CN=Example Request");
    private static final Instant fixedInstant = Instant.parse("2023-09-28T12:50:00Z");
    private static final Clock fixedClock = Clock.fixed(fixedInstant, UTC);


    @BeforeEach
    void setUp() {
        Security.addProvider(new BouncyCastleProvider());
    }

    private X509Certificate sign(String lifetime) throws Exception {
        var keyPair = createPrivateKey();
        var cert = createCert(keyPair);
        var privateKey = keyPair.getPrivate();
        var csr = createCSR(keyPair);
        final Duration certificateLifetime = getCertificateLifetime(lifetime);
        return new CsrSigner(fixedClock).sign(privateKey, cert, csr, certificateLifetime);
    }


    @Test
    void testMismatchIntermediateCA() throws Exception {
        final org.graylog.security.certutil.KeyPair rootCa = CERTIFICATE_GENERATOR.generateKeyPair(CertRequest.selfSigned("rootCA").validity(Duration.ofDays(30)));
        final org.graylog.security.certutil.KeyPair intermediateCa = CERTIFICATE_GENERATOR.generateKeyPair(CertRequest.signed("intermediateCa", rootCa).validity(Duration.ofDays(30)));

        final KeyPair nodeKeyPair = createPrivateKey();
        var csr = createCSR(nodeKeyPair);
        final Duration certificateLifetime = getCertificateLifetime("P6M");

        // notice the mismatch between private key and certificate!
        final CsrSigner signer = new CsrSigner(fixedClock);
        Assertions.assertThatThrownBy(()  -> signer.sign(intermediateCa.privateKey(), rootCa.certificate(), csr, certificateLifetime))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Provided CA private key doesn't correspond to provided CA certificate!");
    }

    private static Duration getCertificateLifetime(String lifetime) {
        final RenewalPolicy rp = new RenewalPolicy(RenewalPolicy.Mode.AUTOMATIC, lifetime);
        return rp.parsedCertificateLifetime();
    }

    @Test
    void testSigningCertWithTwoHoursLifetime() throws Exception {
        var result = sign("PT2H");
        assertThat(result).isNotNull();
        assertThat(result.getNotAfter()).isEqualTo(fixedInstant.plus(2, ChronoUnit.HOURS));
    }

    @Test
    void testSigningCertWithSixMonthsLifetime() throws Exception {
        var result = sign("P6M");
        assertThat(result).isNotNull();
        assertThat(result.getNotAfter()).isEqualTo(fixedInstant.plus(180, ChronoUnit.DAYS));
    }

    /**
     * X509 certificates don't handle Y10K problem correctly, failing to parse
     * any date after 9999-12-31. Let's make sure we limit cert validity in a way
     * that prevents this.
     */
    @Test
    void testSigningCertY10k() throws Exception {
        var result = sign("P9999999D");
        assertThat(result).isNotNull();

        final Instant y10k = LocalDate.of(10000, 1, 1)
                .atStartOfDay(UTC)
                .toInstant();

        assertThat(result.getNotAfter()).isBefore(y10k);
    }

    @Test
    void usesRequestedAlternativeNamesWithoutResolvingThem() throws Exception {
        // an address literal resolves without a DNS lookup, so resolving the DNS name would add it as an IP address
        final String hostname = "10.0.0.7";
        final KeyPair keyPair = createPrivateKey();
        final ExtensionsGenerator extensions = new ExtensionsGenerator();
        extensions.addExtension(Extension.subjectAlternativeName, false, new GeneralNames(new GeneralName[]{
                new GeneralName(GeneralName.dNSName, hostname),
                new GeneralName(GeneralName.iPAddress, "10.0.0.5")
        }));
        final PKCS10CertificationRequest csr = new PKCS10CertificationRequestBuilder(subjectName, SubjectPublicKeyInfo.getInstance(keyPair.getPublic().getEncoded()))
                .addAttribute(PKCSObjectIdentifiers.pkcs_9_at_extensionRequest, extensions.generate())
                .build(new JcaContentSignerBuilder("SHA256withRSA").build(keyPair.getPrivate()));

        final X509Certificate certificate = new CsrSigner(fixedClock).sign(keyPair.getPrivate(), createCert(keyPair), csr, getCertificateLifetime("P6M"));

        assertThat(certificate.getSubjectAlternativeNames()).containsExactlyInAnyOrder(
                List.of(GeneralName.dNSName, hostname),
                List.of(GeneralName.iPAddress, "10.0.0.5"),
                List.of(GeneralName.dNSName, "localhost"),
                List.of(GeneralName.iPAddress, "127.0.0.1"),
                List.of(GeneralName.iPAddress, "0:0:0:0:0:0:0:1")
        );
    }

    private PKCS10CertificationRequest createCSR(KeyPair keyPair) throws OperatorCreationException {
        var contentSigner = new JcaContentSignerBuilder("SHA256withRSA").build(keyPair.getPrivate());
        var pkcs10Builder = new PKCS10CertificationRequestBuilder(subjectName, SubjectPublicKeyInfo.getInstance(keyPair.getPublic().getEncoded()));

        return pkcs10Builder.build(contentSigner);
    }

    private X509Certificate createCert(KeyPair keyPair) throws OperatorCreationException, CertificateException {
        var startDate = Date.from(Instant.now());
        var endDate = Date.from(Instant.now().plus(365, ChronoUnit.DAYS));

        var serialNumber = new BigInteger(128, new SecureRandom());

        var certBuilder = new X509v3CertificateBuilder(
                subjectName,
                serialNumber,
                startDate,
                endDate,
                subjectName,
                SubjectPublicKeyInfo.getInstance(keyPair.getPublic().getEncoded())
        );

        var privateKey = keyPair.getPrivate();
        var certHolder = certBuilder.build(
                new org.bouncycastle.operator.jcajce.JcaContentSignerBuilder("SHA256WithRSA")
                        .setProvider("BC")
                        .build(privateKey)
        );

        return new JcaX509CertificateConverter().setProvider("BC").getCertificate(certHolder);
    }

    private KeyPair createPrivateKey() throws NoSuchAlgorithmException, NoSuchProviderException {
        KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance("RSA", "BC");

        keyPairGenerator.initialize(2048);

        return keyPairGenerator.generateKeyPair();
    }
}
