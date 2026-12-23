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

import jakarta.annotation.Nullable;
import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.asn1.x9.X9ECParameters;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.openssl.PEMEncryptedKeyPair;
import org.bouncycastle.openssl.PEMKeyPair;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder;
import org.bouncycastle.openssl.jcajce.JcePEMDecryptorProviderBuilder;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;

import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Reads certificate bundles. Parsing puts the certificates into chain order and rejects bundles that do not form
 * one chain. It verifies no signatures, that is {@link ChainValidator}'s job.
 */
public final class CertificateBundles {
    private CertificateBundles() {
    }

    /**
     * Reads the certificates and at most one private key from PEM text, in any order.
     *
     * @param keyPassword the password of an encrypted private key, or null if the key is not encrypted
     * @throws IllegalArgumentException if the text holds no certificate, more than one key, something that is
     *                                  neither, or certificates that do not form one chain
     */
    public static CertificateBundle parsePem(String pem, @Nullable char[] keyPassword) {
        final List<X509Certificate> certificates = new ArrayList<>();
        final List<PrivateKey> keys = new ArrayList<>();
        final JcaX509CertificateConverter certificateConverter = new JcaX509CertificateConverter().setProvider(PkiProvider.name());
        final JcaPEMKeyConverter keyConverter = new JcaPEMKeyConverter().setProvider(PkiProvider.name());

        try (PEMParser parser = new PEMParser(new StringReader(pem))) {
            Object object;
            while ((object = parser.readObject()) != null) {
                switch (object) {
                    case X509CertificateHolder holder -> certificates.add(certificateConverter.getCertificate(holder));
                    case PrivateKeyInfo keyInfo -> keys.add(keyConverter.getPrivateKey(keyInfo));
                    case PEMKeyPair keyPair -> keys.add(keyConverter.getPrivateKey(keyPair.getPrivateKeyInfo()));
                    case PKCS8EncryptedPrivateKeyInfo encrypted -> keys.add(keyConverter.getPrivateKey(
                            encrypted.decryptPrivateKeyInfo(new JceOpenSSLPKCS8DecryptorProviderBuilder()
                                    .setProvider(PkiProvider.name())
                                    .build(requirePassword(keyPassword)))));
                    case PEMEncryptedKeyPair encrypted -> keys.add(keyConverter.getPrivateKey(
                            encrypted.decryptKeyPair(new JcePEMDecryptorProviderBuilder()
                                    .setProvider(PkiProvider.name())
                                    .build(requirePassword(keyPassword))).getPrivateKeyInfo()));
                    case ASN1ObjectIdentifier ignored -> {
                        // The "EC PARAMETERS" block that openssl ecparam writes before an EC key. The key that
                        // follows names its curve itself.
                    }
                    case X9ECParameters ignored -> {
                        // The same block with explicit curve parameters.
                    }
                    default -> throw new IllegalArgumentException(
                            f("Bundle holds an unsupported PEM object: %s", object.getClass().getSimpleName()));
                }
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException(f("Cannot read PEM bundle: %s", e.getMessage()), e);
        }

        if (keys.size() > 1) {
            throw new IllegalArgumentException(f("Bundle holds %d private keys, at most one is supported", keys.size()));
        }
        final Optional<PrivateKey> key = keys.stream().findFirst();
        return new CertificateBundle(order(certificates, key), key);
    }

    /**
     * Reads the certificates and at most one private key from a PKCS#12 keystore.
     *
     * @throws IllegalArgumentException if the keystore cannot be opened, holds no certificate or more than one
     *                                  key, or its certificates do not form one chain
     */
    public static CertificateBundle parsePkcs12(byte[] keystore, char[] password) {
        try {
            final KeyStore keyStore = KeyStore.getInstance("PKCS12");
            keyStore.load(new ByteArrayInputStream(keystore), password);

            final List<String> aliases = Collections.list(keyStore.aliases());
            final List<String> keyAliases = new ArrayList<>();
            for (final String alias : aliases) {
                if (keyStore.isKeyEntry(alias)) {
                    keyAliases.add(alias);
                }
            }
            if (keyAliases.size() > 1) {
                throw new IllegalArgumentException(f("Keystore holds %d private keys, at most one is supported", keyAliases.size()));
            }

            final List<X509Certificate> certificates = new ArrayList<>();
            Optional<PrivateKey> key = Optional.empty();
            if (keyAliases.size() == 1) {
                final String alias = keyAliases.getFirst();
                if (!(keyStore.getKey(alias, password) instanceof PrivateKey privateKey)) {
                    throw new IllegalArgumentException("Keystore entry is not a private key");
                }
                key = Optional.of(KeyUtils.toBc(privateKey));
                final Certificate[] chain = keyStore.getCertificateChain(alias);
                if (chain != null) {
                    for (final Certificate certificate : chain) {
                        certificates.add(asX509(certificate));
                    }
                }
            }
            // Certificates stored next to the key count too, as in a PEM bundle: they either extend the chain or
            // the bundle is rejected. Certificates already read with the key's chain are dropped when ordering.
            for (final String alias : aliases) {
                if (keyStore.isCertificateEntry(alias)) {
                    certificates.add(asX509(keyStore.getCertificate(alias)));
                }
            }
            return new CertificateBundle(order(certificates, key), key);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException(f("Cannot read PKCS#12 keystore: %s", e.getMessage()), e);
        }
    }

    private static char[] requirePassword(@Nullable char[] password) {
        if (password == null) {
            throw new IllegalArgumentException("The private key is encrypted, but no password was given");
        }
        return password;
    }

    private static X509Certificate asX509(Certificate certificate) {
        if (certificate instanceof X509Certificate x509) {
            return KeyUtils.toBc(x509);
        }
        throw new IllegalArgumentException("Bundle holds a certificate that is not X.509");
    }

    /**
     * Puts certificates into chain order by matching issuer names to subject names.
     */
    private static List<X509Certificate> order(List<X509Certificate> unordered, Optional<PrivateKey> key) {
        final List<X509Certificate> certificates = List.copyOf(new LinkedHashSet<>(unordered));
        if (certificates.isEmpty()) {
            throw new IllegalArgumentException("Bundle holds no certificate");
        }

        final List<X509Certificate> starts;
        if (key.isPresent()) {
            starts = certificates.stream().filter(c -> KeyUtils.matches(key.get(), c.getPublicKey())).toList();
            if (starts.isEmpty()) {
                throw new IllegalArgumentException("The private key does not belong to any certificate in the bundle");
            }
        } else {
            starts = certificates.stream()
                    .filter(candidate -> certificates.stream().noneMatch(other -> other != candidate && isIssuedBy(other, candidate)))
                    .toList();
        }
        if (starts.size() != 1) {
            throw new IllegalArgumentException("The certificates in the bundle do not form a single chain");
        }

        final List<X509Certificate> chain = new ArrayList<>();
        X509Certificate current = starts.getFirst();
        chain.add(current);
        while (!isSelfIssued(current)) {
            final X509Certificate child = current;
            final List<X509Certificate> issuers = certificates.stream()
                    .filter(candidate -> candidate != child && isIssuedBy(child, candidate))
                    .toList();
            if (issuers.isEmpty()) {
                break;
            }
            if (issuers.size() > 1 || chain.contains(issuers.getFirst())) {
                throw new IllegalArgumentException("The certificates in the bundle do not form a single chain");
            }
            current = issuers.getFirst();
            chain.add(current);
        }

        if (chain.size() != certificates.size()) {
            throw new IllegalArgumentException("The bundle holds certificates that are not part of the chain");
        }
        return chain;
    }

    private static boolean isIssuedBy(X509Certificate certificate, X509Certificate issuer) {
        return certificate.getIssuerX500Principal().equals(issuer.getSubjectX500Principal());
    }

    private static boolean isSelfIssued(X509Certificate certificate) {
        return isIssuedBy(certificate, certificate);
    }
}
