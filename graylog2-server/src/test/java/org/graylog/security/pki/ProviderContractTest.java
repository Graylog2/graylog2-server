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

import org.bouncycastle.jcajce.interfaces.BCKey;
import org.bouncycastle.jcajce.interfaces.BCX509Certificate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every key and certificate the core hands out is a BouncyCastle object, wherever it came from. Callers rely on
 * this: BouncyCastle's TLS only takes BouncyCastle objects, and the JDK names Ed25519 keys differently.
 */
class ProviderContractTest {
    private static final char[] PASSWORD = "secret".toCharArray();

    static Stream<Algorithm> algorithms() {
        return Stream.of(Algorithms.ED25519, Algorithms.RSA_3072, Algorithms.ECDSA_P256, Algorithms.ECDSA_P384);
    }

    @ParameterizedTest
    @MethodSource("algorithms")
    void generatedKeysAndCertificatesAreBouncyCastleObjects(Algorithm algorithm) {
        final KeyPair keyPair = PkiTestSupport.keyPair(algorithm);
        final GeneratedCertificate root = PkiTestSupport.root(algorithm);

        assertBc(keyPair.getPrivate(), keyPair.getPublic());
        assertBc(root.certificate(), root.privateKey(), root.certificate().getPublicKey());
    }

    @ParameterizedTest
    @MethodSource("algorithms")
    void parsedPemIsBouncyCastleObjects(Algorithm algorithm) throws Exception {
        final GeneratedCertificate root = PkiTestSupport.root(algorithm);
        final String certificatePem = PemUtils.toPem(root.certificate());
        final String keyPem = PemUtils.toPem(root.privateKey());

        assertBc(PemUtils.parseCertificate(certificatePem), PemUtils.parsePrivateKey(keyPem),
                PemUtils.parsePublicKey(PemUtils.toPem(root.certificate().getPublicKey())));

        final CertificateBundle bundle = CertificateBundles.parsePem(certificatePem + keyPem, null);
        assertBc(bundle.chain().getFirst(), bundle.privateKey().orElseThrow());
    }

    @ParameterizedTest
    @MethodSource("algorithms")
    void objectsFromAJdkKeystoreBecomeBouncyCastleObjects(Algorithm algorithm) throws Exception {
        final GeneratedCertificate root = PkiTestSupport.root(algorithm);
        final KeyStore keyStore = jdkKeyStore(root);

        final Issuer issuer = Issuer.fromKeyStore(keyStore, "ca", PASSWORD);
        assertBc(issuer.certificate(), issuer.privateKey());
        assertThat(issuer.certificate()).isEqualTo(root.certificate());

        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        keyStore.store(bytes, PASSWORD);
        final CertificateBundle bundle = CertificateBundles.parsePkcs12(bytes.toByteArray(), PASSWORD);
        assertBc(bundle.chain().getFirst(), bundle.privateKey().orElseThrow());
    }

    @ParameterizedTest
    @MethodSource("algorithms")
    void issuedCertificatesAreBouncyCastleObjectsEvenFromAJdkIssuer(Algorithm algorithm) throws Exception {
        final GeneratedCertificate root = PkiTestSupport.root(algorithm);
        final Issuer jdkIssuer = new Issuer(jdk(root.certificate()), jdk(root.privateKey()), List.of());
        final IssuanceProfile profile = IssuanceProfile.builder("test")
                .generatedKey(algorithm)
                .usage(Usage.TLS_CLIENT)
                .subject(SubjectPolicy.fromRequest())
                .build();

        final GeneratedCertificate issued = new CertificateIssuer(PkiTestSupport.CLOCK)
                .issue(profile, jdkIssuer, IssuanceRequest.of(SubjectName.cn("client"), Duration.ofDays(1)));

        assertBc(issued.certificate(), issued.privateKey(), issued.certificate().getPublicKey());
    }

    @Test
    void ed25519KeysCarryOneNameAndAreRecognisedUnderBoth() throws Exception {
        final KeyPair bc = PkiTestSupport.keyPair(Algorithms.ED25519);
        final PrivateKey jdkPrivate = jdk(bc.getPrivate());
        final PublicKey jdkPublic = KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(bc.getPublic().getEncoded()));

        assertThat(jdkPrivate.getAlgorithm()).isEqualTo("EdDSA");
        assertThat(KeyUtils.toBc(jdkPrivate).getAlgorithm()).isEqualTo("Ed25519");
        assertThat(KeyUtils.toBc(jdkPublic).getAlgorithm()).isEqualTo("Ed25519");
        assertThat(Algorithm.of(jdkPublic)).isEqualTo(Algorithms.ED25519);
        assertThat(Algorithms.ED25519.isKeyType("EdDSA")).isTrue();
        assertThat(Algorithms.ED25519.isKeyType("Ed25519")).isTrue();
        assertThat(Algorithms.ED25519.isKeyType("RSA")).isFalse();
        assertThat(KeyUtils.matches(jdkPrivate, bc.getPublic())).isTrue();
    }

    private static KeyStore jdkKeyStore(GeneratedCertificate root) throws Exception {
        final KeyStore keyStore = KeyStore.getInstance("PKCS12");
        keyStore.load(null, null);
        keyStore.setKeyEntry("ca", jdk(root.privateKey()), PASSWORD, new Certificate[]{jdk(root.certificate())});
        return keyStore;
    }

    private static PrivateKey jdk(PrivateKey key) throws Exception {
        final String name = key.getAlgorithm().startsWith("EC") ? "EC" : key.getAlgorithm();
        return KeyFactory.getInstance(name).generatePrivate(new PKCS8EncodedKeySpec(key.getEncoded()));
    }

    private static X509Certificate jdk(X509Certificate certificate) throws Exception {
        return (X509Certificate) CertificateFactory.getInstance("X.509")
                .generateCertificate(new ByteArrayInputStream(certificate.getEncoded()));
    }

    private static void assertBc(Object... objects) {
        for (final Object object : objects) {
            if (object instanceof X509Certificate) {
                assertThat(object).isInstanceOf(BCX509Certificate.class);
            } else {
                assertThat(object).isInstanceOf(BCKey.class);
            }
        }
    }
}
