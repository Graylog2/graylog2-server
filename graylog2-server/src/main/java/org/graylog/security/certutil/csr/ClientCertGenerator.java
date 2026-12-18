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
package org.graylog.security.certutil.csr;

import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import jakarta.inject.Inject;
import org.bouncycastle.openssl.PKCS8Generator;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.openssl.jcajce.JcaPKCS8Generator;
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8EncryptorBuilder;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.OutputEncryptor;
import org.bouncycastle.util.io.pem.PemObject;
import org.graylog.security.certutil.CaKeystore;
import org.graylog.security.certutil.csr.exceptions.ClientCertGenerationException;
import org.graylog.security.pki.GeneratedCertificate;
import org.graylog2.indexer.security.SecurityAdapter;

import java.io.IOException;
import java.io.StringWriter;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.List;

public class ClientCertGenerator {
    private final CaKeystore caKeystore;
    private final SecurityAdapter securityAdapter;

    @Inject
    public ClientCertGenerator(CaKeystore caKeystore,
                               final SecurityAdapter securityAdapter) {
        this.caKeystore = caKeystore;
        this.securityAdapter = securityAdapter;
    }

    public ClientCert generateClientCert(final String principal,
                                         final List<String> roles,
                                         @Nullable final String privateKeyPassword,
                                         Duration certificateLifetime) throws ClientCertGenerationException {

        try {
            final GeneratedCertificate generated = caKeystore.issueRestClientCertificate(principal, certificateLifetime);
            roles.forEach(role -> {
                securityAdapter.addUserToRoleMapping(role, principal);
            });
            return toClientCert(principal, roles, generated, privateKeyPassword);
        } catch (Exception e) {
            throw new ClientCertGenerationException("Failed to generate client certificate: " + e.getMessage(), e);
        }
    }

    @Nonnull
    private ClientCert toClientCert(String principal, List<String> roles, GeneratedCertificate generated, @Nullable String privateKeyPassword) throws IOException, OperatorCreationException {
        final String caCertificate = serializeAsPEM(generated.chain().getFirst());
        final String privateKey = serializePrivateKey(generated.privateKey(), privateKeyPassword);
        final String certificate = serializeAsPEM(generated.certificate());
        return new ClientCert(principal, roles, caCertificate, privateKey, certificate);
    }

    private String serializePrivateKey(PrivateKey privateKey, @Nullable String privateKeyPassword) throws IOException, OperatorCreationException {
        if (privateKeyPassword == null || privateKeyPassword.isEmpty()) {
            return serializeAsPEM(privateKey);
        } else {
            return encryptPrivateKey(privateKey, privateKeyPassword);
        }
    }

    private String encryptPrivateKey(PrivateKey privateKey, @Nonnull String privateKeyPassword) throws OperatorCreationException, IOException {
        OutputEncryptor encryptor =
                new JceOpenSSLPKCS8EncryptorBuilder(PKCS8Generator.AES_256_CBC)
                        .setRandom(new SecureRandom())
                        .setPassword(privateKeyPassword.toCharArray())
                        .build();
        PemObject pemObj = new JcaPKCS8Generator(privateKey, encryptor).generate();
        return serializeAsPEM(pemObj);
    }

    public void removeCertFor(final String role, final String principal) throws IOException {
        securityAdapter.removeUserFromRoleMapping(role, principal);
    }

    private String serializeAsPEM(final Object o) throws IOException {
        var writer = new StringWriter();
        try (JcaPEMWriter jcaPEMWriter = new JcaPEMWriter(writer)) {
            jcaPEMWriter.writeObject(o);
        }
        return writer.toString();
    }
}
