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

import org.bouncycastle.asn1.x509.KeyPurposeId;
import org.bouncycastle.asn1.x509.KeyUsage;
import org.bouncycastle.operator.OperatorCreationException;
import org.graylog2.security.encryption.EncryptedValueService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

/**
 * The previous entry point for creating certificates, kept so existing callers and their tests keep working.
 * <p>
 * It builds nothing itself any more. Every method delegates to {@link CertificateIssuer} and converts the result
 * with {@link CertificateEntries}. New code uses those two classes with an {@link IssuanceProfile} or a
 * {@link CaProfile}. This class goes away once its callers have moved.
 */
public class CertificateBuilder {
    /**
     * What {@link #signCsr} has always enforced: an Ed25519 key, a client certificate, a subject chosen by the
     * caller and no subject alternative names.
     */
    private static final IssuanceProfile SIGN_CSR_PROFILE = IssuanceProfile.builder("collector-agent")
            .subjectKeys(AllowedKeys.of(Algorithms.ED25519))
            .usage(Usage.TLS_CLIENT)
            .subject(SubjectPolicy.fromRequest())
            .sans(SanPolicy.NONE)
            .build();

    private final String productName;
    private final CertificateIssuer issuer;
    private final CertificateEntries entries;

    /**
     * Creates a new CertificateBuilder.
     *
     * @param encryptedValueService service for encrypting private keys before storage
     * @param productName           the product name to include as Organization (O=) in certificate subject DNs
     */
    public CertificateBuilder(EncryptedValueService encryptedValueService, String productName, Clock clock) {
        this.productName = productName;
        this.issuer = new CertificateIssuer(clock);
        this.entries = new CertificateEntries(encryptedValueService, clock);
    }

    private SubjectName subject(String commonName) {
        return SubjectName.cn(commonName).o(productName);
    }

    /**
     * Creates a self-signed root CA certificate without a path length limit.
     *
     * @param commonName the common name for the CA certificate
     * @param algorithm  the algorithm to use for key generation and signing
     * @param validity   the validity period of the certificate
     * @return a CertificateEntry with encrypted private key and PEM-encoded certificate (no ID - not yet saved)
     * @throws Exception if certificate creation fails
     */
    public CertificateEntry createRootCa(String commonName, Algorithm algorithm, Duration validity) throws Exception {
        return entries.toEntry(issuer.createRootCa(CaProfile.unlimited(algorithm, validity), subject(commonName)));
    }

    /**
     * Creates an intermediate CA certificate signed by the specified issuer. The new CA uses the issuer's key
     * algorithm and has {@code pathLen:0}, so it can only sign end-entity certificates.
     *
     * @param commonName the common name for the intermediate CA certificate
     * @param issuer     the issuing CA's certificate entry (must contain the private key)
     * @param validity   the validity period of the certificate
     * @return a CertificateEntry with encrypted private key and PEM-encoded certificate (no ID - not yet saved)
     * @throws Exception if certificate creation fails
     */
    public CertificateEntry createIntermediateCa(String commonName, CertificateEntry issuer, Duration validity) throws Exception {
        final Issuer signer = entries.toIssuer(issuer);
        return entries.toEntry(this.issuer.createIntermediateCa(
                CaProfile.withPathLength(signer.algorithm(), 0, validity), signer, subject(commonName)));
    }

    /**
     * Creates an end-entity certificate signed by the specified issuer.
     *
     * @param commonName   the common name for the end-entity certificate
     * @param issuer       the issuing CA's certificate entry (must contain the private key)
     * @param keyUsageBits the key usage bits (e.g., {@link KeyUsage#digitalSignature})
     * @param validity     the validity period of the certificate
     * @return a CertificateEntry with encrypted private key and PEM-encoded certificate (no ID - not yet saved)
     * @throws Exception if certificate creation fails
     */
    public CertificateEntry createEndEntityCert(String commonName, CertificateEntry issuer, int keyUsageBits, Duration validity) throws Exception {
        return createEndEntityCert(commonName, issuer, keyUsageBits, null, validity);
    }

    /**
     * Creates an end-entity certificate signed by the specified issuer, with an optional Extended Key Usage extension.
     *
     * @param commonName   the common name for the end-entity certificate
     * @param issuer       the issuing CA's certificate entry (must contain the private key)
     * @param keyUsageBits the key usage bits (e.g., {@link KeyUsage#digitalSignature})
     * @param ekuPurpose   the extended key usage purpose (e.g., {@link KeyPurposeId#id_kp_serverAuth}), or null to omit EKU
     * @param validity     the validity period of the certificate
     * @return a CertificateEntry with encrypted private key and PEM-encoded certificate (no ID - not yet saved)
     * @throws Exception if certificate creation fails
     */
    public CertificateEntry createEndEntityCert(String commonName, CertificateEntry issuer, int keyUsageBits,
                                                KeyPurposeId ekuPurpose, Duration validity) throws Exception {
        return createEndEntityCert(commonName, issuer, keyUsageBits, ekuPurpose, validity, List.of());
    }

    /**
     * Creates an end-entity certificate signed by the specified issuer, with optional Extended Key Usage
     * and Subject Alternative Name (SAN) extensions. The new key uses the issuer's key algorithm.
     *
     * @param commonName   the common name for the end-entity certificate
     * @param issuer       the issuing CA's certificate entry (must contain the private key)
     * @param keyUsageBits the key usage bits (e.g., {@link KeyUsage#digitalSignature})
     * @param ekuPurpose   the extended key usage purpose (e.g., {@link KeyPurposeId#id_kp_serverAuth}), or null to omit EKU
     * @param validity     the validity period of the certificate
     * @param dnsNames     DNS names to include as Subject Alternative Names, or empty list to omit SAN
     * @return a CertificateEntry with encrypted private key and PEM-encoded certificate (no ID - not yet saved)
     * @throws Exception if certificate creation fails
     */
    public CertificateEntry createEndEntityCert(String commonName, CertificateEntry issuer, int keyUsageBits,
                                                KeyPurposeId ekuPurpose, Duration validity,
                                                List<String> dnsNames) throws Exception {
        final Issuer signer = entries.toIssuer(issuer);
        final List<San> sans = dnsNames == null ? List.of() : dnsNames.stream().map(San::dns).toList();
        final List<KeyPurposeId> extendedKeyUsages = ekuPurpose == null ? List.of() : List.of(ekuPurpose);
        return entries.toEntry(this.issuer.issueWithoutProfile(signer, signer.algorithm(), subject(commonName),
                keyUsageBits, extendedKeyUsages, sans, validity));
    }

    /**
     * Creates a Certificate Signing Request (CSR) for a given key pair and common name.
     * <p>
     * This method is primarily used for testing; in production, agents generate their own CSRs.
     *
     * @param keyPair    the key pair to create the CSR for
     * @param commonName the common name to include in the CSR subject
     * @return the PEM-encoded CSR as a byte array
     * @throws IOException               if encoding fails
     * @throws OperatorCreationException if the content signer cannot be created
     */
    public byte[] createCsr(KeyPair keyPair, String commonName) throws IOException, OperatorCreationException {
        return PemUtils.toPem(Csrs.create(keyPair, subject(commonName), List.of())).getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Signs a Certificate Signing Request (CSR) and produces an X.509 client certificate.
     * <p>
     * Accepting only {@link VerifiedCsr} guarantees the CSR's self-signature has already been
     * verified (see {@link PemUtils#parseCsr(String)}), so the requester has proven possession of
     * the private key. The CSR's key must be Ed25519, and its subject is ignored in favour of {@code subjectCn}.
     *
     * @param csr       the signature-verified CSR
     * @param issuer    the issuing CA's certificate entry (must contain the private key)
     * @param subjectCn the common name for the certificate subject (CSR subject is ignored)
     * @param validity  the validity period of the certificate
     * @return the signed X509Certificate
     * @throws Exception                if signing fails
     * @throws IllegalArgumentException if the CSR public key is not Ed25519
     */
    public X509Certificate signCsr(VerifiedCsr csr, CertificateEntry issuer, String subjectCn, Duration validity)
            throws Exception {
        return this.issuer.issue(SIGN_CSR_PROFILE, entries.toIssuer(issuer), csr,
                IssuanceRequest.of(subject(subjectCn), validity));
    }
}
