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

import io.netty.buffer.ByteBufAllocator;
import io.netty.handler.ssl.ClientAuth;
import io.netty.handler.ssl.SslContextBuilder;
import io.netty.handler.ssl.SslHandler;
import io.netty.handler.ssl.SslProvider;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.jsse.provider.BouncyCastleJsseProvider;

import javax.net.ssl.SSLException;
import javax.net.ssl.SSLParameters;
import java.security.Provider;
import java.security.Security;
import java.util.concurrent.Executor;

/**
 * Builds the TLS server side of the collector ingest endpoint: mutual TLS 1.3 with the collector CA, and the hybrid
 * key exchange group {@value #KEY_EXCHANGE_GROUP} only.
 * <p>
 * The endpoint runs on the BouncyCastle TLS provider. The JRE's TLS implementation has hybrid key exchange groups only
 * from Java 21.0.14 on, and the server also runs on earlier Java 21 releases. BoringSSL ({@link SslProvider#OPENSSL})
 * has them, but it doesn't request Ed25519 client certificates: its default list of accepted signature algorithms
 * lacks Ed25519, and netty-tcnative offers no way to change it.
 * <p>
 * The BouncyCastle TLS provider only accepts BouncyCastle key and certificate objects for the server identity, which
 * {@link org.graylog.security.pki.PemUtils} provides.
 */
@Singleton
public class CollectorTLSUtils {
    static final String TLS_PROTOCOL = "TLSv1.3";

    /**
     * The only key exchange group the endpoint accepts. Every collector release offers it and sends a key share for
     * it, so handshakes need no extra round trip.
     */
    static final String KEY_EXCHANGE_GROUP = "X25519MLKEM768";

    /**
     * Read by the BouncyCastle TLS provider when an SSL context is initialized. Without it, the provider runs the
     * whole handshake, including the trust manager's checks, on the thread that calls the engine: the event loop.
     */
    static final String DELEGATED_TASKS_PROPERTY = "org.bouncycastle.jsse.server.enableDelegatedTasks";

    private final CollectorCaKeyManager keyManager;
    private final CollectorCaTrustManager trustManager;
    private final Executor certVerificationExecutor;

    @Inject
    public CollectorTLSUtils(CollectorCaKeyManager keyManager,
                             CollectorCaTrustManager trustManager,
                             @CollectorCertVerificationExecutor Executor certVerificationExecutor) {
        this.keyManager = keyManager;
        this.trustManager = trustManager;
        this.certVerificationExecutor = certVerificationExecutor;
    }

    /**
     * Creates a new {@link SslContextBuilder} configured for the OTLP server endpoint.
     * <p>
     * The builder is configured with:
     * <ul>
     *   <li>The BouncyCastle TLS provider and TLS 1.3 only</li>
     *   <li>The OTLP server certificate and private key for server identity</li>
     *   <li>Client authentication required (mTLS)</li>
     *   <li>The signing cert as the trust anchor for validating client certificates</li>
     * </ul>
     * The key exchange group is set per connection, see {@link #newServerSslHandler(ByteBufAllocator)}.
     *
     * @return a configured SslContextBuilder ready to be built
     */
    public SslContextBuilder newServerSslContextBuilder() {
        enableDelegatedTasks();
        try {
            // The Collector only has access to the CA cert, so we need to have the intermediate signing cert
            // in the key cert chain.
            return SslContextBuilder.forServer(keyManager)
                    .sslProvider(SslProvider.JDK)
                    .sslContextProvider(TlsProviderHolder.PROVIDER)
                    .protocols(TLS_PROTOCOL)
                    .clientAuth(ClientAuth.REQUIRE)
                    .trustManager(trustManager);
        } catch (Exception e) {
            throw new RuntimeException("Failed to create OTLP server SSL context", e);
        }
    }

    /**
     * Creates an {@link SslHandler} for the OTLP server endpoint whose TLS handshake delegated
     * tasks run on the {@link CollectorCertVerificationExecutor} rather than the Netty event loop.
     * <p>
     * The TLS engine performs client-certificate validation
     * ({@link CollectorCaTrustManager#checkClientTrusted}) as a delegated task; passing the executor
     * to {@code newHandler} makes Netty run those tasks — including any MongoDB-backed instance
     * binding lookup — off the event loop. Prefer this over building the context and creating the
     * handler directly, so neither the executor nor the key exchange group is accidentally omitted.
     *
     * @param alloc the allocator for the new handler
     * @return an {@link SslHandler} configured for mTLS with off-loop handshake task execution
     */
    public SslHandler newServerSslHandler(ByteBufAllocator alloc) throws SSLException {
        final SslHandler handler = newServerSslContextBuilder().build().newHandler(alloc, certVerificationExecutor);
        final SSLParameters parameters = handler.engine().getSSLParameters();
        parameters.setNamedGroups(new String[]{KEY_EXCHANGE_GROUP});
        handler.engine().setSSLParameters(parameters);
        return handler;
    }

    private static void enableDelegatedTasks() {
        // An explicit setting, such as -D on the command line, takes precedence
        if (System.getProperty(DELEGATED_TASKS_PROPERTY) == null) {
            System.setProperty(DELEGATED_TASKS_PROPERTY, "true");
        }
    }

    private static final class TlsProviderHolder {
        static {
            // The TLS provider needs the BouncyCastle provider registered, for its "DEFAULT" SecureRandom
            Security.addProvider(new BouncyCastleProvider());
        }

        // Not registered with java.security.Security: only the collector ingest endpoint uses it. The provider looks
        // up its primitives in the JCA default order, so symmetric ciphers keep the JRE's accelerated implementations.
        private static final Provider PROVIDER = new BouncyCastleJsseProvider();
    }
}
