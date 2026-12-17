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

import jakarta.inject.Inject;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.glassfish.jersey.media.multipart.FormDataBodyPart;
import org.graylog.security.certutil.ca.exceptions.CACreationException;
import org.graylog.security.certutil.ca.exceptions.KeyStoreStorageException;
import org.graylog.security.certutil.cert.CertificateChain;
import org.graylog.security.pki.CertificateIssuer;
import org.graylog.security.pki.Csrs;
import org.graylog.security.pki.GeneratedCertificate;
import org.graylog.security.pki.IssuanceRejectedException;
import org.graylog.security.pki.IssuanceRequest;
import org.graylog.security.pki.Issuer;
import org.graylog.security.pki.SubjectName;
import org.graylog.security.pki.VerifiedCsr;
import org.graylog2.bootstrap.preflight.web.resources.model.CertificateAuthorityInformation;
import org.graylog2.cluster.certificates.CertificateSigningRequest;
import org.graylog2.plugin.certificates.RenewalPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.StringWriter;
import java.security.KeyStoreException;
import java.security.Security;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import static org.graylog.security.certutil.CertConstants.CA_KEY_ALIAS;
import static org.graylog2.shared.utilities.StringUtils.f;

public class CaKeystore {

    static {
        Security.addProvider(new org.bouncycastle.jce.provider.BouncyCastleProvider());
    }

    private static final Logger LOG = LoggerFactory.getLogger(CaKeystore.class);
    private final CaPersistenceService caPersistenceService;
    private final CertificateIssuer certificateIssuer;
    private final NodeSans nodeSans;

    public static final int DEFAULT_SELFSIGNED_VALIDITY_DAYS = 10 * 365;

    @Inject
    public CaKeystore(final CaPersistenceService caPersistenceService) {
        this(caPersistenceService, new CertificateIssuer(Clock.systemUTC()), new NodeSans());
    }

    CaKeystore(CaPersistenceService caPersistenceService, CertificateIssuer certificateIssuer, NodeSans nodeSans) {
        this.caPersistenceService = caPersistenceService;
        this.certificateIssuer = certificateIssuer;
        this.nodeSans = nodeSans;
    }

    /**
     * Signs a Data Node's request for the certificate it runs OpenSearch and its REST API with.
     *
     * @param certificateLifetime the lifetime from the renewal policy. A value outside the range the node profile
     *                            allows is moved to the nearest allowed one.
     * @throws CaKeystoreException       if no usable CA is configured
     * @throws IssuanceRejectedException if the request is not a valid CSR or does not satisfy the node profile
     */
    public synchronized CertificateChain signCertificateRequest(CertificateSigningRequest request, Duration certificateLifetime) throws CaKeystoreException {
        final Issuer issuer = loadIssuer();
        LOG.info("Signing certificate for  node {}, subject: {}", request.nodeId(), request.request().getSubject());
        final VerifiedCsr csr;
        try {
            csr = Csrs.parseDer(request.request().getEncoded());
        } catch (IOException | CertificateException e) {
            throw new IssuanceRejectedException(f("The certificate signing request of node %s is not valid: %s", request.nodeId(), e.getMessage()));
        }
        final Duration lifetime = DataNodeProfiles.clampLifetime(DataNodeProfiles.NODE, certificateLifetime);
        final X509Certificate certificate = certificateIssuer.issue(DataNodeProfiles.NODE, issuer, csr,
                IssuanceRequest.of(nodeSans.forCsr(csr), lifetime));
        return new CertificateChain(certificate, List.of(issuer.certificate()));
    }

    /**
     * Generates a key and a client certificate for a principal that OpenSearch maps to roles.
     *
     * @throws CaKeystoreException       if no usable CA is configured
     * @throws IssuanceRejectedException if the name or the lifetime does not satisfy the REST client profile
     */
    public GeneratedCertificate issueRestClientCertificate(String principal, Duration certificateLifetime) throws CaKeystoreException {
        final Issuer issuer = loadIssuer();
        final SubjectName subject;
        try {
            subject = SubjectName.cn(principal);
        } catch (IllegalArgumentException e) {
            throw new IssuanceRejectedException(e.getMessage());
        }
        return certificateIssuer.issue(DataNodeProfiles.REST_CLIENT, issuer, IssuanceRequest.of(subject, certificateLifetime));
    }

    /**
     * Generates a key and the short-lived client certificate that OpenSearch accepts as administrator.
     *
     * @throws CaKeystoreException if no usable CA is configured
     */
    public GeneratedCertificate issueOpensearchAdminCertificate() throws CaKeystoreException {
        return certificateIssuer.issue(DataNodeProfiles.OPENSEARCH_ADMIN, loadIssuer(),
                IssuanceRequest.of(DataNodeProfiles.OPENSEARCH_ADMIN_LIFETIME));
    }

    /**
     * The issuer holds the CA's private key and must not leave this class.
     */
    private synchronized Issuer loadIssuer() throws CaKeystoreException {
        final CaKeystoreWithPassword caKeystore = loadKeystore().orElseThrow(() -> new CaKeystoreException("Can't sign certificates, no CA configured!"));
        return CaIssuers.fromKeystore(caKeystore.keyStore(), caKeystore.password().toCharArray());
    }

    public synchronized boolean exists() {
        try {
            return loadKeystore().isPresent();
        } catch (CaKeystoreException e) {
            LOG.error("Failed to load CA keystore", e);
            return false;
        }
    }

    public synchronized Optional<CertificateAuthorityInformation> getInformation() {
        try {
            return caPersistenceService.get();
        } catch (KeyStoreStorageException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * NEVER EVER allow the keystore to escape this abstraction. It contains a private key for the
     * CA and we need to protect it.
     */
    private Optional<CaKeystoreWithPassword> loadKeystore() throws CaKeystoreException {
        try {
            return caPersistenceService.loadKeyStore();
        } catch (KeyStoreStorageException e) {
            throw new CaKeystoreException(e);
        }
    }

    public CertificateAuthorityInformation createSelfSigned(String organization) throws CaKeystoreException {
        try {
            return caPersistenceService.create(organization, DEFAULT_SELFSIGNED_VALIDITY_DAYS);
        } catch (CACreationException | KeyStoreStorageException | KeyStoreException e) {
            throw new RuntimeException(e);
        }
    }

    public void createFromUpload(String password, List<FormDataBodyPart> files) throws CaKeystoreException {
        try {
            caPersistenceService.upload(password, files);
        } catch (CACreationException e) {
            throw new CaKeystoreException(e);
        }
    }

    /**
     * @return PEM encoded public key of the CA.
     */
    public Optional<String> getEncodedCertificate() {
        return loadKeystore()
                .map(CaKeystoreWithPassword::keyStore)
                .map(ks -> {
            final Certificate caPublicKey;
            try {
                caPublicKey = ks.getCertificate(CertConstants.CA_KEY_ALIAS);
                return encodeAsPem(caPublicKey);
            } catch (KeyStoreException | IOException e) {
                throw new RuntimeException("Failed to obtain CA public key", e);
            }
        });
    }

    private static String encodeAsPem(final Object o) throws IOException {
        var writer = new StringWriter();
        try (JcaPEMWriter jcaPEMWriter = new JcaPEMWriter(writer)) {
            jcaPEMWriter.writeObject(o);
        }
        return writer.toString();
    }

    public void reset() {
        caPersistenceService.startOver();
    }

    public Optional<Date> getCertificateExpiration() {
        return loadKeystore()
                .map(CaKeystoreWithPassword::keyStore)
                .map(keyStore -> {
            try {
                final Certificate certificate = keyStore.getCertificate(CA_KEY_ALIAS);
                return ((X509Certificate) certificate).getNotAfter();
            } catch (KeyStoreException e) {
                throw new RuntimeException(e);
            }
        });
    }
}
