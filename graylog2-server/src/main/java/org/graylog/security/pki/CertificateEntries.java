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

import org.graylog2.security.encryption.EncryptedValueService;

import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * The adapter between the storage-free types of the PKI core and {@link CertificateEntry}, the form in which
 * certificates and their encrypted keys are stored in MongoDB.
 */
public final class CertificateEntries {
    private final EncryptedValueService encryptedValueService;
    private final Clock clock;

    public CertificateEntries(EncryptedValueService encryptedValueService, Clock clock) {
        this.encryptedValueService = encryptedValueService;
        this.clock = clock;
    }

    /**
     * Decrypts the entry's private key and builds an issuer from it.
     *
     * @throws IllegalArgumentException if the entry has no private key, is not a CA, or its key does not match
     */
    public Issuer toIssuer(CertificateEntry entry) {
        if (entry.privateKey() == null || !entry.privateKey().isSet()) {
            throw new IllegalArgumentException(f("Certificate entry <%s> has no private key and cannot sign", entry.subjectDn()));
        }
        try {
            final X509Certificate certificate = PemUtils.parseCertificate(entry.certificate());
            final PrivateKey privateKey = PemUtils.parsePrivateKey(encryptedValueService.decrypt(entry.privateKey()));
            final List<X509Certificate> chain = new ArrayList<>();
            for (final String pem : entry.issuerChain()) {
                chain.add(PemUtils.parseCertificate(pem));
            }
            return new Issuer(certificate, privateKey, chain);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new PkiException(f("Cannot read certificate entry <%s>", entry.subjectDn()), e);
        }
    }

    /**
     * Encrypts the private key and builds an entry that has no ID yet, ready to be inserted.
     */
    public CertificateEntry toEntry(GeneratedCertificate generated) {
        final X509Certificate certificate = generated.certificate();
        try {
            final List<String> issuerChain = new ArrayList<>();
            for (final X509Certificate issuer : generated.chain()) {
                issuerChain.add(PemUtils.toPem(issuer));
            }
            return new CertificateEntry(
                    null, // ID assigned on save
                    PemUtils.computeFingerprint(certificate),
                    PemUtils.extractSubjectKeyIdentifier(certificate)
                            .orElseThrow(() -> new IllegalArgumentException("Certificate has no SKI")),
                    PemUtils.extractAuthorityKeyIdentifier(certificate),
                    encryptedValueService.encrypt(PemUtils.toPem(generated.privateKey())),
                    PemUtils.toPem(certificate),
                    issuerChain,
                    certificate.getSubjectX500Principal().getName(),
                    certificate.getIssuerX500Principal().getName(),
                    certificate.getNotBefore().toInstant(),
                    certificate.getNotAfter().toInstant(),
                    Instant.now(clock)
            );
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new PkiException(f("Cannot store certificate <%s>", certificate.getSubjectX500Principal().getName()), e);
        }
    }
}
