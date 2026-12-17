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
import jakarta.annotation.Nullable;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Singleton;
import com.google.common.net.InetAddresses;
import org.apache.commons.lang3.RandomStringUtils;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.pkcs.PKCS10CertificationRequest;
import org.graylog.security.certutil.DataNodeProfiles;
import org.graylog.security.certutil.KeyPair;
import org.graylog.security.certutil.cert.CertificateChain;
import org.graylog.security.certutil.csr.InMemoryKeystoreInformation;
import org.graylog.security.certutil.csr.exceptions.CSRGenerationException;
import org.graylog.security.certutil.keystore.storage.KeystoreUtils;
import org.graylog.security.pki.CertificateIssuer;
import org.graylog.security.pki.ChainValidationException;
import org.graylog.security.pki.ChainValidator;
import org.graylog.security.pki.Csrs;
import org.graylog.security.pki.GeneratedCertificate;
import org.graylog.security.pki.IssuanceRequest;
import org.graylog.security.pki.KeyUtils;
import org.graylog.security.pki.San;
import org.graylog.security.pki.SubjectName;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.security.auth.x500.X500Principal;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.Key;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.Security;
import java.security.UnrecoverableKeyException;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.CertificateParsingException;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Duration;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.graylog.security.certutil.CertConstants.PKCS12;
import static org.graylog2.shared.utilities.StringUtils.f;

@Singleton
public class DatanodeKeystore {

    static {
        Security.addProvider(new org.bouncycastle.jce.provider.BouncyCastleProvider());
    }

    private static final RandomStringUtils RANDOM_STRING_UTILS = RandomStringUtils.secure();
    private static final Path DATANODE_KEYSTORE_FILE = Path.of("keystore.jks");
    public static String DATANODE_KEY_ALIAS = "datanode";
    public static final Duration DEFAULT_SELFSIGNED_CERT_VALIDITY = DataNodeProfiles.PLACEHOLDER_LIFETIME;

    private static final Logger LOG = LoggerFactory.getLogger(DatanodeKeystore.class);
    private final Path keystoreFile;
    private final String passwordSecret;

    private final EventBus eventBus;
    private final Clock clock = Clock.systemUTC();
    private final CertificateIssuer certificateIssuer = new CertificateIssuer(clock);

    @Inject
    public DatanodeKeystore(DatanodeDirectories datanodeDirectories, final @Named("password_secret") String passwordSecret, EventBus eventBus) {
        this.keystoreFile = datanodeDirectories.getConfigurationTargetDir().resolve(DATANODE_KEYSTORE_FILE);
        this.passwordSecret = passwordSecret;
        this.eventBus = eventBus;
    }

    public synchronized boolean exists() {
        return Files.exists(keystoreFile);
    }

    public synchronized boolean hasSignedCertificate() throws DatanodeKeystoreException {
        return !isSelfSignedDatanodeCert(loadKeystore());
    }

    public synchronized static boolean isSignedCertificateChain(KeyStore keystore) throws DatanodeKeystoreException {
        return !isSelfSignedDatanodeCert(keystore);
    }

    private static boolean isSelfSignedDatanodeCert(KeyStore keystore) throws DatanodeKeystoreException {
        try {
            final Certificate certificate = keystore.getCertificate(DATANODE_KEY_ALIAS);
            if (certificate instanceof X509Certificate nodeCert) {
                return nodeCert.getIssuerX500Principal().equals(nodeCert.getSubjectX500Principal());
            } else {
                throw new DatanodeKeystoreException("Unsupported type of data node certificate: " + certificate.getClass());
            }
        } catch (KeyStoreException e) {
            throw new DatanodeKeystoreException("Failed to check if datanode certificate is self-signed.", e);
        }
    }

    public synchronized KeyStore revokeSignedCertificate() throws DatanodeKeystoreException {
        final KeyStore cert = initWithSelfSignedCertificate();
        eventBus.post(new DatanodeCertificateRevokedEvent());
        return cert;
    }

    public KeyStore initWithSelfSignedCertificate() throws DatanodeKeystoreException {
        try {
            final GeneratedCertificate placeholder = certificateIssuer.selfSigned(DataNodeProfiles.PLACEHOLDER,
                    IssuanceRequest.of(DataNodeProfiles.PLACEHOLDER_LIFETIME));
            final KeyStore keystore = KeyStore.getInstance(PKCS12);
            keystore.load(null, null);
            keystore.setKeyEntry(DATANODE_KEY_ALIAS, placeholder.privateKey(), passwordSecret.toCharArray(),
                    new Certificate[]{placeholder.certificate()});
            return create(keystore);
        } catch (Exception e) {
            throw new DatanodeKeystoreException(e);
        }
    }

    public synchronized KeyStore create(KeyPair keyPair) throws DatanodeKeystoreException {
        try {
            return create(keyPair.toKeystore(DATANODE_KEY_ALIAS, passwordSecret.toCharArray()));
        } catch (Exception e) {
            throw new DatanodeKeystoreException(e);
        }
    }

    public synchronized KeyStore create(KeyStore keystore) throws DatanodeKeystoreException {
        return persistKeystore(keystore, true);
    }

    public synchronized void replaceCertificatesInKeystore(CertificateChain certificateChain) throws DatanodeKeystoreException {
        try {
            final KeyStore keystore = loadKeystore();
            Key privateKey = keystore.getKey(DATANODE_KEY_ALIAS, passwordSecret.toCharArray());

            final X509Certificate datanodeCert = (X509Certificate) keystore.getCertificate(DATANODE_KEY_ALIAS);
            verifyReceivedCertificate(certificateChain, privateKey);
            boolean hasIssuerChanged = !isSameIssuer(datanodeCert, certificateChain.signedCertificate());

            // replace the existing self-signed certificates chain with the signed chain from the event
            keystore.setKeyEntry(DATANODE_KEY_ALIAS, privateKey, passwordSecret.toCharArray(), certificateChain.toCertificateChainArray());
            persistKeystore(keystore, hasIssuerChanged);
            LOG.info("Persisting signed certificates to the datanode keystore finished");
        } catch (KeyStoreException | NoSuchAlgorithmException | UnrecoverableKeyException e) {
            throw new DatanodeKeystoreException(e);
        }
    }

    /**
     * Refuses a certificate that was issued for another key, or that the CA certificate delivered with it did
     * not sign. The keystore would otherwise hold a certificate that OpenSearch cannot use.
     */
    private void verifyReceivedCertificate(CertificateChain certificateChain, Key privateKey) throws DatanodeKeystoreException {
        final X509Certificate received = certificateChain.signedCertificate();
        if (!(privateKey instanceof PrivateKey key) || !KeyUtils.matches(key, received.getPublicKey())) {
            throw new DatanodeKeystoreException(f("The received certificate <%s> was not issued for this data node's key",
                    received.getSubjectX500Principal().getName()));
        }
        final List<X509Certificate> caCertificates = certificateChain.caCertificates();
        if (caCertificates == null || caCertificates.isEmpty()) {
            throw new DatanodeKeystoreException(f("The received certificate <%s> came without the certificate of its CA",
                    received.getSubjectX500Principal().getName()));
        }
        try {
            ChainValidator.validatePath(received, List.of(), Set.of(caCertificates.getFirst()), clock.instant());
        } catch (ChainValidationException e) {
            throw new DatanodeKeystoreException(e);
        }
    }

    private boolean isSameIssuer(X509Certificate currentCert, X509Certificate receivedNewCert) {
        return currentCert.getIssuerX500Principal().equals(receivedNewCert.getIssuerX500Principal());
    }

    private synchronized KeyStore persistKeystore(KeyStore keystore, boolean issuerChanged) throws DatanodeKeystoreException {
        try (FileOutputStream fos = new FileOutputStream(keystoreFile.toFile())) {
            keystore.store(fos, passwordSecret.toCharArray());
        } catch (IOException | CertificateException | KeyStoreException | NoSuchAlgorithmException e) {
            throw new DatanodeKeystoreException(e);
        }
        triggerChangeEvent(keystore, issuerChanged);
        return keystore;
    }

    private void triggerChangeEvent(KeyStore keystore, boolean issuerChanged) throws DatanodeKeystoreException {
        if (isSignedCertificateChain(keystore)) {
            if(issuerChanged) {
                LOG.info("Datanode certificate issuer changed, triggering change event");
                eventBus.post(new DatanodeCertificateChangedEvent());
            } else {
                LOG.info("Datanode certificate renewed, triggering renewal event. New certificate serial number: {}",
                        getCertificateSerialNumber(keystore));
                eventBus.post(new DatanodeCertificateRenewedEvent());
            }
        }
    }

    private static BigInteger getCertificateSerialNumber(KeyStore keystore) throws DatanodeKeystoreException {
        try {
            final X509Certificate datanodeCert = (X509Certificate) keystore.getCertificate(DATANODE_KEY_ALIAS);
            return datanodeCert.getSerialNumber();
        } catch (KeyStoreException e) {
            throw new DatanodeKeystoreException("Failed to read datanode certificate serial number.", e);
        }
    }

    private synchronized KeyStore loadKeystore() throws DatanodeKeystoreException {
        try (FileInputStream fis = new FileInputStream(keystoreFile .toFile())) {
            KeyStore keystore = KeyStore.getInstance(PKCS12);
            keystore.load(fis, passwordSecret.toCharArray());
            return keystore;
        } catch (IOException | CertificateException | KeyStoreException | NoSuchAlgorithmException e) {
            throw new DatanodeKeystoreException(e);
        }
    }

    public synchronized InMemoryKeystoreInformation getSafeCopy() throws DatanodeKeystoreException {
        final char[] randomKeystorePassword = RANDOM_STRING_UTILS.nextAlphanumeric(256).toCharArray();
        try {
            final KeyStore reencrypted = KeystoreUtils.newStoreCopyContent(loadKeystore(), passwordSecret.toCharArray(), randomKeystorePassword);
            return new InMemoryKeystoreInformation(reencrypted, randomKeystorePassword);
        } catch (GeneralSecurityException | IOException e) {
            throw new DatanodeKeystoreException(e);
        }
    }

    public synchronized PKCS10CertificationRequest createCertificateSigningRequest(String hostname, List<String> altNames) throws DatanodeKeystoreException, CSRGenerationException {
        try {
            final KeyStore keystore = loadKeystore();
            final java.security.KeyPair keyPair = new java.security.KeyPair(
                    keystore.getCertificate(DATANODE_KEY_ALIAS).getPublicKey(),
                    (PrivateKey) keystore.getKey(DATANODE_KEY_ALIAS, passwordSecret.toCharArray()));

            final Set<String> names = new LinkedHashSet<>();
            names.add(hostname);
            if (altNames != null) {
                names.addAll(altNames);
            }
            final List<San> sans = names.stream().map(DatanodeKeystore::toSan).toList();

            // The subject as the JDK encodes it, which is what data nodes have always sent. OpenSearch refuses
            // to reload a certificate whose subject differs from the one it runs with, down to the string type.
            final SubjectName subject = SubjectName.of(new X500Principal(f("CN=%s", hostname)));
            try (PEMParser parser = new PEMParser(new StringReader(Csrs.create(keyPair, subject, sans)))) {
                return (PKCS10CertificationRequest) parser.readObject();
            }
        } catch (DatanodeKeystoreException e) {
            throw e;
        } catch (Exception e) {
            throw new CSRGenerationException("Failed to generate Certificate Signing Request", e);
        }
    }

    private static San toSan(String name) {
        return InetAddresses.isInetAddress(name) ? new San.Ip(InetAddresses.forString(name)) : new San.Dns(name);
    }

    @Nullable
    public synchronized Date getCertificateExpiration() {
        return withSignedCertificate(X509Certificate::getNotAfter);
    }

    /**
     * @return the serial number of the currently persisted datanode certificate, or {@code null} if it's still
     * self-signed (i.e. not yet provisioned by the CA). Useful to identify a specific certificate (e.g. to confirm
     * that a particular renewal has actually been picked up somewhere) without handing out the certificate itself.
     */
    @Nullable
    public synchronized BigInteger getCertificateSerialNumber() {
        return withSignedCertificate(X509Certificate::getSerialNumber);
    }

    @Nullable
    private <T> T withSignedCertificate(Function<X509Certificate, T> extractor) {
        try {
            final KeyStore keystore = loadKeystore();
            if (isSignedCertificateChain(keystore)) {
                final X509Certificate datanodeCert = (X509Certificate) keystore.getCertificate(DATANODE_KEY_ALIAS);
                return extractor.apply(datanodeCert);
            } else {
                return null;
            }
        } catch (KeyStoreException | DatanodeKeystoreException e) {
            throw new RuntimeException(e);
        }
    }

    public synchronized Set<String> getSubjectAlternativeNames() {
        try {
            final Certificate certificate = loadKeystore().getCertificate(DATANODE_KEY_ALIAS);
            final X509Certificate cert = (X509Certificate) certificate;
            return cert.getSubjectAlternativeNames().stream()
                    .map(san -> san.get(1))
                    .map(Object::toString)
                    .collect(Collectors.toSet());
        } catch (KeyStoreException | DatanodeKeystoreException | CertificateParsingException e) {
            throw new RuntimeException(e);
        }
    }
}
