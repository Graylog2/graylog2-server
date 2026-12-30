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

import org.bouncycastle.openssl.PKCS8Generator;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.openssl.jcajce.JcaPKCS8Generator;
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8EncryptorBuilder;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.ByteArrayOutputStream;
import java.io.StringWriter;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.graylog.security.pki.PkiTestSupport.CLOCK;
import static org.graylog.security.pki.PkiTestSupport.NOW;

class ChainValidatorTest {
    private static final char[] PASSWORD = "bundle-password".toCharArray();
    private static final AllowedKeys DATA_NODE_CA_KEYS = AllowedKeys.rsaAtLeast(3072).or(AllowedKeys.of(Algorithms.ECDSA_P384));
    private static final ChainRequirements ISSUING_CA = new ChainRequirements(true, false, DATA_NODE_CA_KEYS, Duration.ofDays(30));
    private static final ChainRequirements ISSUING_CA_WITH_ROOT = new ChainRequirements(true, true, DATA_NODE_CA_KEYS, Duration.ofDays(30));
    private static final IssuanceProfile LEAF = IssuanceProfile.builder("leaf")
            .generatedKey(Algorithms.ECDSA_P384)
            .usage(Usage.TLS_SERVER)
            .subject(SubjectPolicy.fromRequest())
            .build();

    private static final CertificateIssuer ISSUER = new CertificateIssuer(CLOCK);
    private static GeneratedCertificate root;
    private static GeneratedCertificate intermediate;
    private static GeneratedCertificate issuing;

    @BeforeAll
    static void createHierarchy() {
        root = PkiTestSupport.root(Algorithms.RSA_3072);
        intermediate = ISSUER.createIntermediateCa(CaProfile.unlimited(Algorithms.ECDSA_P384, Duration.ofDays(1000)),
                root.asIssuer(), SubjectName.cn("Company Intermediate"));
        issuing = ISSUER.createIntermediateCa(CaProfile.withPathLength(Algorithms.ECDSA_P384, 0, Duration.ofDays(500)),
                intermediate.asIssuer(), SubjectName.cn("Graylog Issuing CA"));
    }

    private static String pem(Object... objects) throws Exception {
        final StringWriter writer = new StringWriter();
        try (JcaPEMWriter pemWriter = new JcaPEMWriter(writer)) {
            for (final Object object : objects) {
                pemWriter.writeObject(object);
            }
        }
        return writer.toString();
    }

    // --- parsing ---

    @Test
    void ordersAShuffledPemBundleByItsKey() throws Exception {
        final String bundle = pem(root.certificate(), issuing.privateKey(), intermediate.certificate(), issuing.certificate());

        final CertificateBundle parsed = CertificateBundles.parsePem(bundle, null);

        assertThat(parsed.chain()).extracting(ChainValidatorTest::cn)
                .containsExactly("Graylog Issuing CA", "Company Intermediate", "RSA-3072 Root");
        assertThat(parsed.privateKey()).isPresent();
        assertThatCode(() -> ChainValidator.validate(parsed, ISSUING_CA_WITH_ROOT, NOW)).doesNotThrowAnyException();
    }

    @Test
    void ordersAPemBundleWithoutAKey() throws Exception {
        final CertificateBundle parsed = CertificateBundles.parsePem(
                pem(intermediate.certificate(), root.certificate(), issuing.certificate()), null);

        assertThat(parsed.chain()).extracting(ChainValidatorTest::cn)
                .containsExactly("Graylog Issuing CA", "Company Intermediate", "RSA-3072 Root");
        assertThat(parsed.privateKey()).isEmpty();
    }

    static Stream<Algorithm> keyAlgorithms() {
        return Stream.of(Algorithms.ED25519, Algorithms.RSA_3072, Algorithms.ECDSA_P256, Algorithms.ECDSA_P384);
    }

    @ParameterizedTest
    @MethodSource("keyAlgorithms")
    void readsUnencryptedKeysOfEveryAlgorithm(Algorithm algorithm) throws Exception {
        final GeneratedCertificate ca = PkiTestSupport.root(algorithm);

        final CertificateBundle parsed = CertificateBundles.parsePem(pem(ca.certificate(), ca.privateKey()), null);

        assertThat(KeyUtils.matches(parsed.privateKey().orElseThrow(), ca.certificate().getPublicKey())).isTrue();
    }

    @Test
    void readsAnEncryptedPkcs8Key() throws Exception {
        final String bundle = pem(issuing.certificate(), encrypted(issuing.privateKey()));

        final CertificateBundle parsed = CertificateBundles.parsePem(bundle, PASSWORD);

        assertThat(KeyUtils.matches(parsed.privateKey().orElseThrow(), issuing.certificate().getPublicKey())).isTrue();
        assertThatThrownBy(() -> CertificateBundles.parsePem(bundle, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no password was given");
        assertThatThrownBy(() -> CertificateBundles.parsePem(bundle, "wrong".toCharArray()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Object encrypted(PrivateKey key) throws Exception {
        return new JcaPKCS8Generator(key, new JceOpenSSLPKCS8EncryptorBuilder(PKCS8Generator.AES_256_CBC)
                .setRandom(new SecureRandom())
                .setPassword(PASSWORD)
                .build()).generate();
    }

    @Test
    void readsAPkcs12Keystore() throws Exception {
        final KeyStore keyStore = KeyStore.getInstance("PKCS12");
        keyStore.load(null, null);
        keyStore.setKeyEntry("ca", issuing.privateKey(), PASSWORD,
                new Certificate[]{issuing.certificate(), intermediate.certificate(), root.certificate()});
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        keyStore.store(out, PASSWORD);

        final CertificateBundle parsed = CertificateBundles.parsePkcs12(out.toByteArray(), PASSWORD);

        assertThat(parsed.chain()).extracting(ChainValidatorTest::cn)
                .containsExactly("Graylog Issuing CA", "Company Intermediate", "RSA-3072 Root");
        assertThat(parsed.privateKey()).isPresent();
        assertThatCode(() -> ChainValidator.validate(parsed, ISSUING_CA_WITH_ROOT, NOW)).doesNotThrowAnyException();
        assertThatThrownBy(() -> CertificateBundles.parsePkcs12(out.toByteArray(), "wrong".toCharArray()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void readsAPkcs12KeystoreThatHoldsTheChainAsSeparateEntries() throws Exception {
        final KeyStore keyStore = KeyStore.getInstance("PKCS12");
        keyStore.load(null, null);
        keyStore.setKeyEntry("ca", issuing.privateKey(), PASSWORD, new Certificate[]{issuing.certificate()});
        keyStore.setCertificateEntry("root", root.certificate());
        keyStore.setCertificateEntry("intermediate", intermediate.certificate());
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        keyStore.store(out, PASSWORD);

        final CertificateBundle parsed = CertificateBundles.parsePkcs12(out.toByteArray(), PASSWORD);

        assertThat(parsed.chain()).extracting(ChainValidatorTest::cn)
                .containsExactly("Graylog Issuing CA", "Company Intermediate", "RSA-3072 Root");
        assertThatCode(() -> ChainValidator.validate(parsed, ISSUING_CA_WITH_ROOT, NOW)).doesNotThrowAnyException();
    }

    @Test
    void rejectsAPkcs12KeystoreWithACertificateOutsideTheChain() throws Exception {
        final KeyStore keyStore = KeyStore.getInstance("PKCS12");
        keyStore.load(null, null);
        keyStore.setKeyEntry("ca", issuing.privateKey(), PASSWORD,
                new Certificate[]{issuing.certificate(), intermediate.certificate(), root.certificate()});
        keyStore.setCertificateEntry("unrelated", PkiTestSupport.root(Algorithms.ED25519).certificate());
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        keyStore.store(out, PASSWORD);

        assertThatThrownBy(() -> CertificateBundles.parsePkcs12(out.toByteArray(), PASSWORD))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not part of the chain");
    }

    @Test
    void skipsTheEcParametersBlockOpensslWritesBeforeAnEcKey() throws Exception {
        final GeneratedCertificate ca = PkiTestSupport.root(Algorithms.ECDSA_P384);
        // What "openssl ecparam -name secp384r1 -genkey" puts in front of the key: the curve's object identifier.
        final String ecParameters = "-----BEGIN EC PARAMETERS-----\nBgUrgQQAIg==\n-----END EC PARAMETERS-----\n";
        final String key = pem(ca.privateKey());
        assertThat(key).as("the traditional EC key form, as openssl ecparam writes it").contains("BEGIN EC PRIVATE KEY");

        final CertificateBundle parsed = CertificateBundles.parsePem(pem(ca.certificate()) + ecParameters + key, null);

        assertThat(KeyUtils.matches(parsed.privateKey().orElseThrow(), ca.certificate().getPublicKey())).isTrue();
    }

    @Test
    void rejectsBundlesThatAreNotOneChain() throws Exception {
        final GeneratedCertificate unrelated = PkiTestSupport.root(Algorithms.ED25519);

        assertThatThrownBy(() -> CertificateBundles.parsePem(pem(issuing.certificate(), intermediate.certificate(), unrelated.certificate()), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("single chain");
        assertThatThrownBy(() -> CertificateBundles.parsePem(pem(issuing.certificate(), issuing.privateKey(), unrelated.certificate()), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not part of the chain");
        assertThatThrownBy(() -> CertificateBundles.parsePem(pem(issuing.certificate(), issuing.privateKey(), intermediate.privateKey()), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("2 private keys");
        assertThatThrownBy(() -> CertificateBundles.parsePem(pem(issuing.certificate(), unrelated.privateKey()), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not belong to any certificate");
        assertThatThrownBy(() -> CertificateBundles.parsePem(pem(issuing.privateKey()), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no certificate");
        assertThatThrownBy(() -> CertificateBundles.parsePem("not pem at all", null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // --- validate ---

    private static CertificateBundle bundle(GeneratedCertificate first, X509Certificate... above) {
        final List<X509Certificate> chain = Stream.concat(Stream.of(first.certificate()), Stream.of(above)).toList();
        return new CertificateBundle(chain, Optional.of(first.privateKey()));
    }

    @Test
    void acceptsAnIssuingCaWithoutItsRootWhenNoRootIsRequired() {
        final CertificateBundle bundle = bundle(issuing, intermediate.certificate());

        assertThatCode(() -> ChainValidator.validate(bundle, ISSUING_CA, NOW)).doesNotThrowAnyException();
        assertThatThrownBy(() -> ChainValidator.validate(bundle, ISSUING_CA_WITH_ROOT, NOW))
                .isInstanceOf(ChainValidationException.class)
                .hasMessageContaining("does not reach a self-signed root")
                .hasMessageContaining("Company Intermediate");
    }

    @Test
    void rejectsAChainThatMatchesByNameButNotBySignature() {
        // Same subject as the real intermediate, different key: a name-only comparison accepts this chain.
        final GeneratedCertificate impostor = ISSUER.createIntermediateCa(
                CaProfile.unlimited(Algorithms.ECDSA_P384, Duration.ofDays(1000)), root.asIssuer(), SubjectName.cn("Company Intermediate"));

        assertThatThrownBy(() -> ChainValidator.validate(bundle(issuing, impostor.certificate(), root.certificate()), ISSUING_CA_WITH_ROOT, NOW))
                .isInstanceOf(ChainValidationException.class)
                .hasMessageContaining("is not signed by");
    }

    @Test
    void rejectsACaBelowAnIssuerWhosePathLengthIsUsedUp() {
        // "Graylog Issuing CA" has path length 0: it may sign end-entity certificates, but no further CA.
        final GeneratedCertificate tooDeep = PkiTestSupport.caSignedWithoutChecks(issuing, "One Level Too Deep");
        final ChainRequirements anyKey = new ChainRequirements(true, true, AllowedKeys.of(Algorithms.ED25519), Duration.ofDays(30));

        assertThatThrownBy(() -> ChainValidator.validate(
                bundle(tooDeep, issuing.certificate(), intermediate.certificate(), root.certificate()), anyKey, NOW))
                .isInstanceOf(ChainValidationException.class)
                .hasMessageContaining("path length")
                .hasMessageContaining("Graylog Issuing CA");
    }

    @Test
    void aLeafDoesNotCountAgainstThePathLength() {
        final GeneratedCertificate leaf = ISSUER.issue(LEAF, issuing.asIssuer(), IssuanceRequest.of(SubjectName.cn("leaf"), Duration.ofDays(90)));
        final ChainRequirements leafRequirements = new ChainRequirements(false, true, AllowedKeys.of(Algorithms.ECDSA_P384), Duration.ofDays(30));

        assertThatCode(() -> ChainValidator.validate(
                bundle(leaf, issuing.certificate(), intermediate.certificate(), root.certificate()), leafRequirements, NOW))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsAKeyThatDoesNotBelongToTheFirstCertificate() {
        final CertificateBundle bundle = new CertificateBundle(List.of(issuing.certificate(), intermediate.certificate()),
                Optional.of(intermediate.privateKey()));

        assertThatThrownBy(() -> ChainValidator.validate(bundle, ISSUING_CA, NOW))
                .isInstanceOf(ChainValidationException.class)
                .hasMessageContaining("private key does not belong");
    }

    @Test
    void rejectsALeafWhereACaIsRequired() {
        final GeneratedCertificate leaf = ISSUER.issue(LEAF, issuing.asIssuer(), IssuanceRequest.of(SubjectName.cn("leaf"), Duration.ofDays(90)));

        assertThatThrownBy(() -> ChainValidator.validate(bundle(leaf, issuing.certificate()), ISSUING_CA, NOW))
                .isInstanceOf(ChainValidationException.class)
                .hasMessageContaining("is not a CA");
    }

    @Test
    void rejectsACertificateIssuedByANonCa() {
        final GeneratedCertificate leaf = ISSUER.issue(LEAF, issuing.asIssuer(), IssuanceRequest.of(SubjectName.cn("leaf"), Duration.ofDays(90)));
        final CertificateBundle bundle = new CertificateBundle(List.of(issuing.certificate(), leaf.certificate()), Optional.empty());

        assertThatThrownBy(() -> ChainValidator.validate(bundle, ISSUING_CA, NOW))
                .isInstanceOf(ChainValidationException.class)
                .hasMessageContaining("is not a CA");
    }

    @Test
    void rejectsKeysTheConsumerDoesNotAllow() {
        final GeneratedCertificate ed25519 = PkiTestSupport.root(Algorithms.ED25519);
        final GeneratedCertificate p256 = PkiTestSupport.root(Algorithms.ECDSA_P256);

        assertThatThrownBy(() -> ChainValidator.validate(bundle(ed25519), ISSUING_CA, NOW))
                .isInstanceOf(ChainValidationException.class)
                .hasMessageContaining("Ed25519 key")
                .hasMessageContaining("RSA of 3072 bits or more, ECDSA-P384");
        assertThatThrownBy(() -> ChainValidator.validate(bundle(p256), ISSUING_CA, NOW))
                .isInstanceOf(ChainValidationException.class)
                .hasMessageContaining("ECDSA-P256 key");
    }

    @Test
    void rejectsExpiredAndNotYetValidCertificates() {
        final CertificateBundle bundle = bundle(issuing, intermediate.certificate(), root.certificate());

        assertThatThrownBy(() -> ChainValidator.validate(bundle, ISSUING_CA, NOW.plus(Duration.ofDays(501))))
                .isInstanceOf(ChainValidationException.class)
                .hasMessageContaining("Graylog Issuing CA")
                .hasMessageContaining("has expired");
        assertThatThrownBy(() -> ChainValidator.validate(bundle, ISSUING_CA, NOW.minus(Duration.ofDays(1))))
                .isInstanceOf(ChainValidationException.class)
                .hasMessageContaining("is not valid yet");
    }

    @Test
    void rejectsACaThatExpiresTooSoon() {
        final Instant nearExpiry = NOW.plus(Duration.ofDays(490));

        assertThatThrownBy(() -> ChainValidator.validate(bundle(issuing, intermediate.certificate()), ISSUING_CA, nearExpiry))
                .isInstanceOf(ChainValidationException.class)
                .hasMessageContaining("must stay valid for at least");
    }

    // --- validatePath ---

    @Test
    void findsAPathThroughIntermediatesGivenInAnyOrder() {
        final GeneratedCertificate leaf = ISSUER.issue(LEAF, issuing.asIssuer(), IssuanceRequest.of(SubjectName.cn("leaf"), Duration.ofDays(90)));

        assertThatCode(() -> ChainValidator.validatePath(leaf.certificate(),
                List.of(intermediate.certificate(), issuing.certificate()), Set.of(root.certificate()), NOW))
                .doesNotThrowAnyException();
    }

    @Test
    void acceptsTheIssuingCaItselfAsTrustAnchor() {
        final GeneratedCertificate leaf = ISSUER.issue(LEAF, issuing.asIssuer(), IssuanceRequest.of(SubjectName.cn("leaf"), Duration.ofDays(90)));

        assertThatCode(() -> ChainValidator.validatePath(leaf.certificate(), List.of(), Set.of(issuing.certificate()), NOW))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsACertificateThatLeadsToNoAnchor() {
        final GeneratedCertificate leaf = ISSUER.issue(LEAF, issuing.asIssuer(), IssuanceRequest.of(SubjectName.cn("leaf"), Duration.ofDays(90)));
        final X509Certificate otherRoot = PkiTestSupport.root(Algorithms.ED25519).certificate();

        assertThatThrownBy(() -> ChainValidator.validatePath(leaf.certificate(),
                List.of(intermediate.certificate(), issuing.certificate()), Set.of(otherRoot), NOW))
                .isInstanceOf(ChainValidationException.class)
                .hasMessageContaining("does not lead to a trusted CA");
        assertThatThrownBy(() -> ChainValidator.validatePath(leaf.certificate(), List.of(), Set.of(root.certificate()), NOW))
                .as("missing intermediates")
                .isInstanceOf(ChainValidationException.class);
        assertThatThrownBy(() -> ChainValidator.validatePath(leaf.certificate(), List.of(), Set.of(), NOW))
                .isInstanceOf(ChainValidationException.class)
                .hasMessageContaining("No trust anchor");
    }

    @Test
    void rejectsAPathAtATimeOutsideTheCertificatesValidity() {
        final GeneratedCertificate leaf = ISSUER.issue(LEAF, issuing.asIssuer(), IssuanceRequest.of(SubjectName.cn("leaf"), Duration.ofDays(90)));

        assertThatThrownBy(() -> ChainValidator.validatePath(leaf.certificate(), List.of(), Set.of(issuing.certificate()),
                NOW.plus(Duration.ofDays(91))))
                .isInstanceOf(ChainValidationException.class);
    }

    private static String cn(X509Certificate certificate) {
        return SubjectName.of(certificate.getSubjectX500Principal()).commonName().orElseThrow();
    }
}
