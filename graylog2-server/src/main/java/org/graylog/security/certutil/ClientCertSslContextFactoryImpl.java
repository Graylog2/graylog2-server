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
import jakarta.inject.Singleton;
import org.apache.commons.lang3.RandomStringUtils;
import org.graylog.security.pki.GeneratedCertificate;
import org.graylog.security.pki.IssuanceRejectedException;
import org.graylog2.indexer.security.IndexerAdminCertConstants;
import org.graylog2.security.TrustManagerAndSocketFactoryProvider;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.security.cert.Certificate;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Mints short-lived in-memory client certificates signed by Graylog's CA and wraps them in an
 * {@link SSLContext} ready for use with HTTPS clients that require certificate-based
 * authentication. The certificate, its private key, and all derived material live only in
 * memory for the duration of the returned context.
 *
 * <p>Requires a configured CA. Returns {@link Optional#empty()} if no CA is present.
 */
@Singleton
public class ClientCertSslContextFactoryImpl implements ClientCertSslContextFactory {

    private static final String KEY_ALIAS = "client";

    private final CaKeystore caKeystore;
    private final TrustManagerAndSocketFactoryProvider trustManagerAndSocketFactoryProvider;

    @Inject
    public ClientCertSslContextFactoryImpl(CaKeystore caKeystore,
                                           TrustManagerAndSocketFactoryProvider trustManagerAndSocketFactoryProvider) {
        this.caKeystore = caKeystore;
        this.trustManagerAndSocketFactoryProvider = trustManagerAndSocketFactoryProvider;
    }

    /**
     * Has Graylog's CA issue a certificate with a fresh key for the given common name, and returns an
     * {@link SSLContext} configured with that certificate for client auth and the platform's configured trust
     * manager for server verification.
     * <p>
     * The OpenSearch administrator name gets the administrator certificate, which always lives for
     * {@link DataNodeProfiles#OPENSEARCH_ADMIN_LIFETIME}. Every other name gets a REST client certificate.
     *
     * @throws IssuanceRejectedException if the name or the lifetime is not allowed for that kind of certificate
     */
    @Override
    public Optional<SSLContext> buildClientCertSslContext(String commonName, Duration certificateLifetime) {
        if (!caKeystore.exists()) {
            return Optional.empty();
        }
        try {
            final GeneratedCertificate generated = issue(commonName, certificateLifetime);

            final char[] keystorePassword = RandomStringUtils.secure().nextAlphanumeric(96).toCharArray();
            final List<Certificate> chain = new ArrayList<>();
            chain.add(generated.certificate());
            chain.addAll(generated.chain());
            final KeyStore signedKeystore = KeyStore.getInstance("PKCS12");
            signedKeystore.load(null, null);
            signedKeystore.setKeyEntry(KEY_ALIAS, generated.privateKey(), keystorePassword, chain.toArray(new Certificate[0]));

            final KeyManagerFactory kmf = KeyManagerFactory.getInstance("SunX509");
            kmf.init(signedKeystore, keystorePassword);
            final X509TrustManager trustManager = trustManagerAndSocketFactoryProvider.getTrustManager();
            final SSLContext sslContext = SSLContext.getInstance("TLS");
            sslContext.init(kmf.getKeyManagers(), new TrustManager[]{trustManager}, new SecureRandom());
            return Optional.of(sslContext);
        } catch (CaKeystoreException | IssuanceRejectedException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(f("Failed to build client-cert SSL context for CN=%s", commonName), e);
        }
    }

    private GeneratedCertificate issue(String commonName, Duration certificateLifetime) {
        if (IndexerAdminCertConstants.ADMIN_CN.equals(commonName)) {
            if (!DataNodeProfiles.OPENSEARCH_ADMIN_LIFETIME.equals(certificateLifetime)) {
                throw new IssuanceRejectedException(f("The OpenSearch administrator certificate is always valid for %s, but %s was requested",
                        DataNodeProfiles.OPENSEARCH_ADMIN_LIFETIME, certificateLifetime));
            }
            return caKeystore.issueOpensearchAdminCertificate();
        }
        return caKeystore.issueRestClientCertificate(commonName, certificateLifetime);
    }
}
