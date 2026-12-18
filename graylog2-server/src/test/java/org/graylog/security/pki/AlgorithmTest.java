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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.spec.ECGenParameterSpec;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AlgorithmTest {

    static Stream<Algorithm> algorithms() {
        return Stream.of(Algorithms.ED25519, Algorithms.RSA_3072, Algorithms.ECDSA_P256, Algorithms.ECDSA_P384);
    }

    @ParameterizedTest
    @MethodSource("algorithms")
    void detectsAlgorithmOfGeneratedKey(Algorithm algorithm) {
        assertThat(Algorithm.of(PkiTestSupport.keyPair(algorithm).getPublic())).isEqualTo(algorithm);
    }

    @ParameterizedTest
    @MethodSource("algorithms")
    void idRoundTrips(Algorithm algorithm) {
        assertThat(Algorithm.byId(algorithm.id())).contains(algorithm);
    }

    @Test
    void idsAreStable() {
        assertThat(Algorithms.ED25519.id()).isEqualTo("Ed25519");
        assertThat(Algorithms.RSA_4096.id()).isEqualTo("RSA-4096");
        assertThat(Algorithms.ECDSA_P256.id()).isEqualTo("ECDSA-P256");
        assertThat(Algorithms.ECDSA_P384.id()).isEqualTo("ECDSA-P384");
    }

    @Test
    void byIdRejectsUnknownNames() {
        assertThat(Algorithm.byId("ML-DSA-65")).isEmpty();
        assertThat(Algorithm.byId("RSA")).isEmpty();
        assertThat(Algorithm.byId(null)).isEmpty();
    }

    @Test
    void existingConstantsAreUsableAsBefore() {
        assertThat(Algorithms.RSA_4096).isEqualTo(new Rsa(4096));
        assertThat(Algorithms.ED25519).isSameAs(EdDsa.ED25519);
    }

    @Test
    void signatureSchemeFollowsFromTheKeyFamily() {
        assertThat(Algorithms.RSA_3072.signatureAlgorithm()).isEqualTo("SHA384withRSA");
        assertThat(new Rsa(2048).signatureAlgorithm()).isEqualTo("SHA384withRSA");
        assertThat(Algorithms.ECDSA_P384.signatureAlgorithm()).isEqualTo("SHA384withECDSA");
        assertThat(Algorithms.ECDSA_P256.signatureAlgorithm()).isEqualTo("SHA256withECDSA");
        assertThat(Algorithms.ED25519.signatureAlgorithm()).isEqualTo("Ed25519");
    }

    @Test
    void detectsKeysCreatedByTheJdkProvider() throws Exception {
        final KeyPair ed25519 = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        assertThat(Algorithm.of(ed25519.getPublic())).isEqualTo(Algorithms.ED25519);

        final KeyPairGenerator ec = KeyPairGenerator.getInstance("EC");
        ec.initialize(new ECGenParameterSpec("secp384r1"));
        assertThat(Algorithm.of(ec.generateKeyPair().getPublic())).isEqualTo(Algorithms.ECDSA_P384);
    }

    @Test
    void reportsTheRealSizeOfAnExistingRsaKey() throws Exception {
        final KeyPairGenerator rsa = KeyPairGenerator.getInstance("RSA");
        rsa.initialize(2048);

        assertThat(Algorithm.of(rsa.generateKeyPair().getPublic())).isEqualTo(new Rsa(2048));
    }

    @Test
    void rejectsUnsupportedCurves() throws Exception {
        final KeyPairGenerator ec = KeyPairGenerator.getInstance("EC");
        ec.initialize(new ECGenParameterSpec("secp521r1"));
        final KeyPair keyPair = ec.generateKeyPair();

        assertThatThrownBy(() -> Algorithm.of(keyPair.getPublic()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported key algorithm");
    }

    @Test
    void rejectsEd448() throws Exception {
        final KeyPair keyPair = KeyPairGenerator.getInstance("Ed448").generateKeyPair();

        assertThatThrownBy(() -> Algorithm.of(keyPair.getPublic()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void refusesToGenerateWeakRsaKeys() {
        assertThatThrownBy(() -> KeyUtils.generateKeyPair(new Rsa(2048)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("3072");
    }

    @Test
    void allowedKeysOfExactAlgorithms() {
        final AllowedKeys allowed = AllowedKeys.of(Algorithms.ED25519, Algorithms.ECDSA_P384);

        assertThat(allowed.allows(Algorithms.ED25519)).isTrue();
        assertThat(allowed.allows(Algorithms.ECDSA_P384)).isTrue();
        assertThat(allowed.allows(Algorithms.ECDSA_P256)).isFalse();
        assertThat(allowed.allows(Algorithms.RSA_4096)).isFalse();
    }

    @Test
    void allowedKeysByRsaSize() {
        final AllowedKeys allowed = AllowedKeys.rsaAtLeast(3072).or(AllowedKeys.of(Algorithms.ECDSA_P384));

        assertThat(allowed.allows(new Rsa(2048))).isFalse();
        assertThat(allowed.allows(Algorithms.RSA_3072)).isTrue();
        assertThat(allowed.allows(new Rsa(8192))).isTrue();
        assertThat(allowed.allows(Algorithms.ECDSA_P384)).isTrue();
        assertThat(allowed.allows(Algorithms.ECDSA_P256)).isFalse();
        assertThat(allowed.allows(Algorithms.ED25519)).isFalse();
        assertThat(allowed).hasToString("RSA of 3072 bits or more, ECDSA-P384");
    }

    @Test
    void allowedKeysNoneAcceptsNothing() {
        assertThat(algorithms()).noneMatch(AllowedKeys.none()::allows);
    }

    @ParameterizedTest
    @MethodSource("algorithms")
    void matchesKeysOfOnePair(Algorithm algorithm) {
        final KeyPair keyPair = PkiTestSupport.keyPair(algorithm);

        assertThat(KeyUtils.matches(keyPair.getPrivate(), keyPair.getPublic())).isTrue();
    }

    @Test
    void doesNotMatchKeysOfDifferentPairs() throws Exception {
        final KeyPair one = PkiTestSupport.keyPair(Algorithms.ED25519);
        final KeyPair other = KeyUtils.generateKeyPair(Algorithms.ED25519);

        assertThat(KeyUtils.matches(one.getPrivate(), other.getPublic())).isFalse();
        assertThat(KeyUtils.matches(one.getPrivate(), PkiTestSupport.keyPair(Algorithms.ECDSA_P384).getPublic())).isFalse();
    }
}
