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

import org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.ExtensionsGenerator;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.pkcs.PKCS10CertificationRequest;
import org.bouncycastle.pkcs.PKCS10CertificationRequestBuilder;
import org.bouncycastle.pkcs.jcajce.JcaPKCS10CertificationRequestBuilder;
import org.graylog2.shared.SuppressForbidden;

import java.io.IOException;
import java.io.StringWriter;
import java.security.KeyPair;
import java.security.cert.CertificateException;
import java.util.List;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Creates and parses PKCS#10 certificate signing requests.
 */
public final class Csrs {
    private Csrs() {
    }

    /**
     * Creates a CSR for the given key pair. The signature scheme follows from the key's algorithm.
     *
     * @param sans the subject alternative names to request, may be empty
     * @return the PEM-encoded request
     */
    public static String create(KeyPair keyPair, SubjectName subject, List<San> sans) {
        try {
            final StringWriter writer = new StringWriter();
            try (JcaPEMWriter pemWriter = new JcaPEMWriter(writer)) {
                pemWriter.writeObject(build(keyPair, subject, sans));
            }
            return writer.toString();
        } catch (Exception e) {
            throw new PkiException(f("Cannot create CSR for <%s>", subject), e);
        }
    }

    /**
     * Creates a CSR for the given key pair. The signature scheme follows from the key's algorithm.
     *
     * @param sans the subject alternative names to request, may be empty
     * @return the DER-encoded request
     */
    public static byte[] createDer(KeyPair keyPair, SubjectName subject, List<San> sans) {
        try {
            return build(keyPair, subject, sans).getEncoded();
        } catch (Exception e) {
            throw new PkiException(f("Cannot create CSR for <%s>", subject), e);
        }
    }

    @SuppressForbidden("The one place that builds certificate signing requests")
    private static PKCS10CertificationRequest build(KeyPair keyPair, SubjectName subject, List<San> sans) throws OperatorCreationException, IOException {
        final ContentSigner signer = new JcaContentSignerBuilder(Algorithm.of(keyPair.getPublic()).signatureAlgorithm())
                .setProvider(PkiProvider.name())
                .build(keyPair.getPrivate());

        final PKCS10CertificationRequestBuilder builder =
                new JcaPKCS10CertificationRequestBuilder(subject.toX500Name(), keyPair.getPublic());
        if (!sans.isEmpty()) {
            final ExtensionsGenerator extensions = new ExtensionsGenerator();
            extensions.addExtension(Extension.subjectAlternativeName, false, Sans.toGeneralNames(sans));
            builder.addAttribute(PKCSObjectIdentifiers.pkcs_9_at_extensionRequest, extensions.generate());
        }
        return builder.build(signer);
    }

    /**
     * Parses a PEM-encoded CSR and verifies its self-signature.
     *
     * @throws CertificateException if the PEM holds no CSR or the signature does not verify
     * @throws IOException          if the PEM cannot be read
     */
    public static VerifiedCsr parse(String pem) throws IOException, CertificateException {
        return PemUtils.parseCsr(pem);
    }

    /**
     * Parses a DER-encoded CSR and verifies its self-signature.
     *
     * @throws CertificateException if the signature does not verify
     * @throws IOException          if the bytes are not a CSR
     */
    public static VerifiedCsr parseDer(byte[] der) throws IOException, CertificateException {
        return VerifiedCsr.verify(new PKCS10CertificationRequest(der));
    }
}
