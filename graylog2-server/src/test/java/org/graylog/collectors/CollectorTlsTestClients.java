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
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.jsse.provider.BouncyCastleJsseProvider;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;

import javax.net.ssl.KeyManager;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509ExtendedKeyManager;
import javax.net.ssl.X509ExtendedTrustManager;
import java.io.IOException;
import java.net.Socket;
import java.security.GeneralSecurityException;
import java.security.Principal;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;

/**
 * TLS client contexts for tests of the collector ingest endpoint. They run on the BouncyCastle TLS provider: like
 * collectors, the clients need the hybrid key exchange, which the JRE's TLS implementation lacks before Java 21.0.14.
 * They trust any server certificate.
 */
public final class CollectorTlsTestClients {
    private CollectorTlsTestClients() {
    }

    /**
     * Creates a client context without a client certificate.
     */
    public static SSLContext sslContext() throws GeneralSecurityException {
        return create(null);
    }

    /**
     * Creates a client context that presents the given key and certificate chain. Like the server, the client only uses
     * BouncyCastle objects for its own identity, so it converts them.
     */
    public static SSLContext sslContext(PrivateKey key, X509Certificate... chain) throws GeneralSecurityException {
        final var provider = new BouncyCastleProvider();
        try {
            final var bcKey = new JcaPEMKeyConverter().setProvider(provider)
                    .getPrivateKey(PrivateKeyInfo.getInstance(key.getEncoded()));
            final var bcChain = new X509Certificate[chain.length];
            for (int i = 0; i < chain.length; i++) {
                bcChain[i] = new JcaX509CertificateConverter().setProvider(provider)
                        .getCertificate(new X509CertificateHolder(chain[i].getEncoded()));
            }
            return create(new KeyManager[]{new FixedKeyManager(bcKey, bcChain)});
        } catch (IOException e) {
            throw new GeneralSecurityException("Couldn't convert the client identity", e);
        }
    }

    private static SSLContext create(@Nullable KeyManager[] keyManagers) throws GeneralSecurityException {
        final SSLContext context = SSLContext.getInstance("TLS", new BouncyCastleJsseProvider());
        context.init(keyManagers, new TrustManager[]{new TrustAllManager()}, null);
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
     * Accepts all server certificates and skips hostname verification.
     * <p>
     * Must extend {@link X509ExtendedTrustManager} (not just {@link javax.net.ssl.X509TrustManager}): the JDK's and
     * the BouncyCastle TLS providers wrap a plain X509TrustManager in a wrapper that adds hostname/IP identity checks,
     * and use an X509ExtendedTrustManager directly.
     */
    private static final class TrustAllManager extends X509ExtendedTrustManager {
        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType) {
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType) {
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType, Socket socket) {
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType, Socket socket) {
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType, SSLEngine engine) {
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType, SSLEngine engine) {
        }

        @Override
        public X509Certificate[] getAcceptedIssuers() {
            return new X509Certificate[0];
        }
    }
}
