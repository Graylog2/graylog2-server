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
package org.graylog.collectors;

import jakarta.annotation.Nullable;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.jsse.provider.BouncyCastleJsseProvider;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;

import javax.net.ssl.CertPathTrustManagerParameters;
import javax.net.ssl.KeyManager;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509ExtendedKeyManager;
import javax.net.ssl.X509ExtendedTrustManager;
import javax.net.ssl.X509TrustManager;
import java.io.IOException;
import java.net.Socket;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.Principal;
import java.security.PrivateKey;
import java.security.cert.CertificateException;
import java.security.cert.PKIXBuilderParameters;
import java.security.cert.X509CertSelector;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.util.Date;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * TLS client contexts for tests of the collector ingest endpoint. They run on the BouncyCastle TLS provider: like
 * collectors, the clients need the hybrid key exchange, which the JRE's TLS implementation lacks before Java 21.0.14.
 * Also like collectors, they trust the collector CA and check that the server certificate has the expected server
 * name.
 */
public final class CollectorTlsTestClients {
    private CollectorTlsTestClients() {
    }

    /**
     * Creates a client context without a client certificate.
     *
     * @param ca         the CA certificate the server chain must lead to
     * @param serverName the DNS name the server certificate must have, the cluster ID for the collector ingest
     *                   endpoint
     * @param checkTime  the time to check the validity of the server chain at
     */
    public static SSLContext sslContext(X509Certificate ca, String serverName, Instant checkTime)
            throws GeneralSecurityException {
        return create(ca, serverName, checkTime, null);
    }

    /**
     * Creates a client context that presents the given key and certificate chain. Like the server, the client only uses
     * BouncyCastle objects for its own identity, so it converts them.
     *
     * @param ca         the CA certificate the server chain must lead to
     * @param serverName the DNS name the server certificate must have, the cluster ID for the collector ingest
     *                   endpoint
     * @param checkTime  the time to check the validity of the server chain at
     */
    public static SSLContext sslContext(X509Certificate ca, String serverName, Instant checkTime, PrivateKey key,
                                        X509Certificate... chain) throws GeneralSecurityException {
        final var provider = new BouncyCastleProvider();
        try {
            final var bcKey = new JcaPEMKeyConverter().setProvider(provider)
                    .getPrivateKey(PrivateKeyInfo.getInstance(key.getEncoded()));
            final var bcChain = new X509Certificate[chain.length];
            for (int i = 0; i < chain.length; i++) {
                bcChain[i] = new JcaX509CertificateConverter().setProvider(provider)
                        .getCertificate(new X509CertificateHolder(chain[i].getEncoded()));
            }
            return create(ca, serverName, checkTime, new KeyManager[]{new FixedKeyManager(bcKey, bcChain)});
        } catch (IOException e) {
            throw new GeneralSecurityException("Couldn't convert the client identity", e);
        }
    }

    private static SSLContext create(X509Certificate ca, String serverName, Instant checkTime,
                                     @Nullable KeyManager[] keyManagers) throws GeneralSecurityException {
        final var provider = new BouncyCastleJsseProvider();

        final var trustStore = KeyStore.getInstance("PKCS12");
        try {
            trustStore.load(null, null);
        } catch (IOException e) {
            throw new GeneralSecurityException("Couldn't create the trust store", e);
        }
        trustStore.setCertificateEntry("ca", ca);
        final var parameters = new PKIXBuilderParameters(trustStore, new X509CertSelector());
        parameters.setRevocationEnabled(false);
        parameters.setDate(Date.from(checkTime));
        final var trustManagerFactory = TrustManagerFactory.getInstance("PKIX", provider);
        trustManagerFactory.init(new CertPathTrustManagerParameters(parameters));
        final var caTrustManager = (X509TrustManager) trustManagerFactory.getTrustManagers()[0];

        final SSLContext context = SSLContext.getInstance("TLS", provider);
        context.init(keyManagers, new TrustManager[]{new ServerTrustManager(caTrustManager, serverName)}, null);
        return context;
    }

    /**
     * Returns a fixed client key and chain. This avoids the PKCS12 keystore chain validation that fails for Ed25519
     * certs.
     */
    private static final class FixedKeyManager extends X509ExtendedKeyManager {
        private static final String ALIAS = "collector";
        private final PrivateKey key;
        private final X509Certificate[] chain;

        FixedKeyManager(PrivateKey key, X509Certificate[] chain) {
            this.key = key;
            this.chain = chain.clone();
        }

        @Override
        public String chooseEngineClientAlias(String[] keyType, Principal[] issuers, SSLEngine engine) {
            return ALIAS;
        }

        @Override
        public String chooseClientAlias(String[] keyType, Principal[] issuers, Socket socket) {
            return ALIAS;
        }

        @Override
        public String[] getClientAliases(String keyType, Principal[] issuers) {
            return new String[]{ALIAS};
        }

        @Override
        public X509Certificate[] getCertificateChain(String alias) {
            return chain.clone();
        }

        @Override
        public PrivateKey getPrivateKey(String alias) {
            return key;
        }

        @Override
        @Nullable
        public String[] getServerAliases(String keyType, Principal[] issuers) {
            return null;
        }

        @Override
        @Nullable
        public String chooseServerAlias(String keyType, Principal[] issuers, Socket socket) {
            return null;
        }
    }

    /**
     * Checks the server chain against the CA and the server name in the server certificate, like a collector does
     * with its CA certificate and server name override.
     * <p>
     * It doesn't check the address the client connects to: the server certificate only names the cluster ID. To skip
     * that check, it must extend {@link X509ExtendedTrustManager}: the JDK's and the BouncyCastle TLS providers wrap a
     * plain {@link X509TrustManager} in a wrapper that adds hostname/IP identity checks, and use an
     * X509ExtendedTrustManager directly. Its connection-aware methods ignore the connection.
     */
    private static final class ServerTrustManager extends X509ExtendedTrustManager {
        private final X509TrustManager caTrustManager;
        private final String serverName;

        ServerTrustManager(X509TrustManager caTrustManager, String serverName) {
            this.caTrustManager = caTrustManager;
            this.serverName = serverName;
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            caTrustManager.checkServerTrusted(chain, authType);
            final var names = chain[0].getSubjectAlternativeNames();
            if (names == null || names.stream().noneMatch(name ->
                    name.get(0).equals(GeneralName.dNSName) && serverName.equals(name.get(1)))) {
                throw new CertificateException(f("The server certificate doesn't have the name %s", serverName));
            }
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType, Socket socket) throws CertificateException {
            checkServerTrusted(chain, authType);
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType, SSLEngine engine) throws CertificateException {
            checkServerTrusted(chain, authType);
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            throw new CertificateException("Client contexts don't check client certificates");
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType, Socket socket) throws CertificateException {
            checkClientTrusted(chain, authType);
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType, SSLEngine engine) throws CertificateException {
            checkClientTrusted(chain, authType);
        }

        @Override
        public X509Certificate[] getAcceptedIssuers() {
            return caTrustManager.getAcceptedIssuers();
        }
    }
}
