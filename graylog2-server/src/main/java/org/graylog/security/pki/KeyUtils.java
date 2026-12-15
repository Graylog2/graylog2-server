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

import java.security.GeneralSecurityException;
import java.security.InvalidAlgorithmParameterException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.NoSuchProviderException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Utilities for cryptographic key pairs.
 */
public final class KeyUtils {
    private static final String SHA256_PREFIX = "SHA256:";
    private static final int MIN_GENERATED_RSA_BITS = 3072;
    private static final SecureRandom RANDOM = new SecureRandom();

    private KeyUtils() {
    }

    /**
     * Generates a cryptographic key pair using the specified algorithm.
     *
     * @param algorithm the algorithm to use for key generation
     * @return a newly generated key pair
     * @throws NoSuchAlgorithmException if the algorithm is not available
     * @throws NoSuchProviderException  if the provider is not available
     * @throws IllegalArgumentException if the algorithm is too weak to generate new keys for
     */
    public static KeyPair generateKeyPair(Algorithm algorithm) throws NoSuchAlgorithmException, NoSuchProviderException {
        final String provider = PkiProvider.name();
        try {
            switch (algorithm) {
                case Rsa rsa -> {
                    if (rsa.bits() < MIN_GENERATED_RSA_BITS) {
                        throw new IllegalArgumentException(f("Refusing to generate an RSA key of %d bits, the minimum is %d",
                                rsa.bits(), MIN_GENERATED_RSA_BITS));
                    }
                    final KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA", provider);
                    keyGen.initialize(rsa.bits(), RANDOM);
                    return keyGen.generateKeyPair();
                }
                case Ecdsa ecdsa -> {
                    final KeyPairGenerator keyGen = KeyPairGenerator.getInstance("EC", provider);
                    keyGen.initialize(new ECGenParameterSpec(ecdsa.curveName()), RANDOM);
                    return keyGen.generateKeyPair();
                }
                case EdDsa ignored -> {
                    return KeyPairGenerator.getInstance("Ed25519", provider).generateKeyPair();
                }
            }
        } catch (InvalidAlgorithmParameterException e) {
            throw new IllegalStateException(f("Cannot generate a key pair for %s", algorithm.id()), e);
        }
    }

    /**
     * Checks that a private key belongs to a public key by signing a random challenge and verifying it.
     *
     * @return false if the keys do not belong together or the public key's algorithm is not supported
     */
    public static boolean matches(PrivateKey privateKey, PublicKey publicKey) {
        try {
            final String signatureAlgorithm = Algorithm.of(publicKey).signatureAlgorithm();
            final byte[] challenge = new byte[32];
            RANDOM.nextBytes(challenge);

            final Signature signer = Signature.getInstance(signatureAlgorithm, PkiProvider.name());
            signer.initSign(privateKey);
            signer.update(challenge);
            final byte[] signature = signer.sign();

            final Signature verifier = Signature.getInstance(signatureAlgorithm, PkiProvider.name());
            verifier.initVerify(publicKey);
            verifier.update(challenge);
            return verifier.verify(signature);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Computes the SHA-256 fingerprint of the public key from the given key pair.
     *
     * @param keyPair the key pair whose public key fingerprint to compute
     * @return the fingerprint in {@code SHA256:<base64>} format (matching ssh-keygen output)
     * @throws NoSuchAlgorithmException if the SHA-256 digest algorithm is not available
     */
    public static String sha256Fingerprint(KeyPair keyPair) throws NoSuchAlgorithmException {
        final MessageDigest digest = MessageDigest.getInstance("SHA-256");
        final byte[] hash = digest.digest(keyPair.getPublic().getEncoded());
        final String encoded = Base64.getEncoder().withoutPadding().encodeToString(hash);
        return SHA256_PREFIX + encoded;
    }
}
