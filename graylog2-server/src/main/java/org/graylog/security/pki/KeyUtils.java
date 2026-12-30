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

import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.asn1.x509.SubjectPublicKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.jcajce.interfaces.BCKey;
import org.bouncycastle.jcajce.interfaces.BCX509Certificate;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.InvalidAlgorithmParameterException;
import java.security.Key;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.NoSuchProviderException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Utilities for cryptographic keys.
 * <p>
 * Key and certificate objects belong to the JCA provider that created them, and providers do not mix freely:
 * BouncyCastle's TLS only takes BouncyCastle objects, and the two name Ed25519 keys differently ({@code Ed25519}
 * in BouncyCastle, {@code EdDSA} in the JDK). Everything this package returns is a BouncyCastle object. Objects
 * that come from elsewhere, such as a keystore the JDK loaded or a TLS session, go through {@code toBc} first.
 * BouncyCastle marks its own objects with the interfaces {@link BCKey} and {@link BCX509Certificate}.
 * To find out what kind of key an object holds, use {@link Algorithm#of(PublicKey)} or
 * {@link Algorithm#isKeyType(String)}, never a comparison of {@link java.security.Key#getAlgorithm()} names.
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
     * @return the same private key as a BouncyCastle object; the argument itself if it already is one
     * @throws PkiException if the key cannot be exported or its algorithm is not supported
     */
    public static PrivateKey toBc(PrivateKey key) {
        if (key instanceof BCKey) {
            return key;
        }
        try {
            return new JcaPEMKeyConverter().setProvider(PkiProvider.name())
                    .getPrivateKey(PrivateKeyInfo.getInstance(requireEncoded(key)));
        } catch (IOException | IllegalArgumentException e) {
            throw new PkiException(f("Cannot convert %s private key", key.getAlgorithm()), e);
        }
    }

    /**
     * @return the same public key as a BouncyCastle object; the argument itself if it already is one
     * @throws PkiException if the key's algorithm is not supported
     */
    public static PublicKey toBc(PublicKey key) {
        if (key instanceof BCKey) {
            return key;
        }
        try {
            return new JcaPEMKeyConverter().setProvider(PkiProvider.name())
                    .getPublicKey(SubjectPublicKeyInfo.getInstance(requireEncoded(key)));
        } catch (IOException | IllegalArgumentException e) {
            throw new PkiException(f("Cannot convert %s public key", key.getAlgorithm()), e);
        }
    }

    /**
     * @return the same certificate as a BouncyCastle object; the argument itself if it already is one
     * @throws PkiException if the certificate cannot be re-read
     */
    public static X509Certificate toBc(X509Certificate certificate) {
        if (certificate instanceof BCX509Certificate) {
            return certificate;
        }
        try {
            return new JcaX509CertificateConverter().setProvider(PkiProvider.name())
                    .getCertificate(new X509CertificateHolder(certificate.getEncoded()));
        } catch (IOException | CertificateException e) {
            throw new PkiException(f("Cannot convert certificate <%s>", certificate.getSubjectX500Principal().getName()), e);
        }
    }

    private static byte[] requireEncoded(Key key) {
        final byte[] encoded = key.getEncoded();
        if (encoded == null) {
            throw new IllegalArgumentException("the key does not allow export");
        }
        return encoded;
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
