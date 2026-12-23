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

import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.Extensions;
import org.bouncycastle.asn1.x509.GeneralNames;
import org.bouncycastle.openssl.PEMException;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;
import org.bouncycastle.operator.ContentVerifierProvider;
import org.bouncycastle.operator.jcajce.JcaContentVerifierProviderBuilder;
import org.bouncycastle.pkcs.PKCS10CertificationRequest;

import java.security.PublicKey;
import java.security.cert.CertificateException;
import java.util.List;
import java.util.Optional;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * A PKCS#10 Certificate Signing Request whose self-signature has been verified.
 * <p>
 * A valid self-signature proves that the requester holds the private key corresponding to the
 * public key carried in the CSR (proof-of-possession). Instances can only be obtained through
 * {@link PemUtils#parseCsr(String)} or {@link #of(PKCS10CertificationRequest)}, both of which
 * perform that verification — so holding a {@code VerifiedCsr} is a compile-time guarantee that
 * the check happened. APIs that must not operate on unverified CSRs, such as
 * {@link CertificateIssuer#issue}, accept this type instead of a raw
 * {@link PKCS10CertificationRequest} to make the verification requirement impossible to skip.
 */
public final class VerifiedCsr {

    private final PKCS10CertificationRequest csr;

    private VerifiedCsr(PKCS10CertificationRequest csr) {
        this.csr = csr;
    }

    /**
     * Verifies the CSR's self-signature and wraps it.
     * <p>
     * This factory is algorithm-agnostic — policy such as "CSRs must use Ed25519" is enforced by
     * the {@link IssuanceProfile} a certificate is issued under, not here.
     *
     * @param csr the parsed CSR
     * @return the signature-verified CSR
     * @throws CertificateException if the CSR's self-signature cannot be verified
     */
    public static VerifiedCsr of(PKCS10CertificationRequest csr) throws CertificateException {
        final boolean signatureValid;
        try {
            final ContentVerifierProvider verifier = new JcaContentVerifierProviderBuilder()
                    .setProvider(PkiProvider.name())
                    .build(csr.getSubjectPublicKeyInfo());
            signatureValid = csr.isSignatureValid(verifier);
        } catch (Exception e) {
            throw new CertificateException("CSR signature verification failed", e);
        }

        if (!signatureValid) {
            throw new CertificateException("CSR signature is invalid");
        }

        return new VerifiedCsr(csr);
    }

    /**
     * @return the request itself, for callers that store or forward it. It is immutable.
     */
    public PKCS10CertificationRequest request() {
        return csr;
    }

    /**
     * @return the algorithm of the public key contained in the CSR
     * @throws IllegalArgumentException if the key cannot be read or its algorithm is not supported
     */
    public Algorithm algorithm() {
        return Algorithm.of(publicKey());
    }

    /**
     * @return the subject exactly as the CSR encodes it
     */
    public SubjectName subject() {
        return SubjectName.of(csr.getSubject());
    }

    /**
     * @return the DNS, IP and email subject alternative names the CSR asks for, empty if it asks for none
     */
    public List<San> requestedSans() {
        final Extensions extensions = csr.getRequestedExtensions();
        if (extensions == null) {
            return List.of();
        }
        final GeneralNames names = GeneralNames.fromExtensions(extensions, Extension.subjectAlternativeName);
        return names == null ? List.of() : Sans.fromGeneralNames(names);
    }

    /**
     * @param oid the extension's object identifier in dotted form
     * @return the DER-encoded value of the requested extension, or empty if the CSR does not ask for it
     */
    public Optional<byte[]> requestedExtension(String oid) {
        final Extensions extensions = csr.getRequestedExtensions();
        if (extensions == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(extensions.getExtension(new ASN1ObjectIdentifier(oid)))
                .map(extension -> extension.getExtnValue().getOctets());
    }

    /**
     * Extracts the public key from the CSR. No algorithm policy is enforced here; the {@link IssuanceProfile}
     * decides which keys a certificate may be issued for.
     *
     * @return the public key contained in the CSR, as a BouncyCastle key object
     * @throws IllegalArgumentException if the CSR's key cannot be read, for example because its algorithm is
     *                                  not supported
     */
    public PublicKey publicKey() {
        try {
            return new JcaPEMKeyConverter()
                    .setProvider(PkiProvider.name())
                    .getPublicKey(csr.getSubjectPublicKeyInfo());
        } catch (PEMException e) {
            throw new IllegalArgumentException(f("Cannot read the public key of the CSR: %s", e.getMessage()), e);
        }
    }
}
