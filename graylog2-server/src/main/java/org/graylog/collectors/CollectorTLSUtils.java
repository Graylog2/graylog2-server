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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLParameters;
import java.security.Provider;
import java.security.Security;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * Builds the TLS server side of the collector ingest endpoint: mutual TLS 1.3 with the collector CA, and the hybrid
 * key exchange groups {@link #KEY_EXCHANGE_GROUPS} only.
 * <p>
 * The endpoint runs on the BouncyCastle TLS provider. The JRE's TLS implementation has hybrid key exchange groups only
 * from Java 21.0.14 on, and the server also runs on earlier Java 21 releases. BoringSSL ({@link SslProvider#OPENSSL})
 * has them, but it doesn't request Ed25519 client certificates: its default list of accepted signature algorithms
 * lacks Ed25519, and netty-tcnative offers no way to change it.
 * <p>
 * The BouncyCastle TLS provider only accepts BouncyCastle key and certificate objects for the server identity, which
 * {@link CollectorCaCache} provides.
 */
@Singleton
public class CollectorTLSUtils {
    private static final Logger LOG = LoggerFactory.getLogger(CollectorTLSUtils.class);
    private static final String TLS_PROTOCOL = "TLSv1.3";

    /**
     * The key exchange groups the endpoint accepts, all of them hybrid. Every collector release offers all three and
     * sends a key share for X25519MLKEM768, so handshakes need no extra round trip. The TLS provider picks the group
     * the client sent a key share for, so the order only matters for clients that sent none for these groups.
     */
    public static final List<String> KEY_EXCHANGE_GROUPS = List.of(
            "X25519MLKEM768",
            "SecP256r1MLKEM768",
            "SecP384r1MLKEM1024");

    /**
     * Read by the BouncyCastle TLS provider when an SSL context is initialized. Without it, the provider runs the
     * whole handshake, including the trust manager's checks, on the thread that calls the engine: the event loop.
     * <p>
     * The server sets it to true at startup, before any SSL context exists, unless it is set explicitly
     * ({@link org.graylog2.bootstrap.CmdLineTool}). As a system property, it applies to every BouncyCastle TLS server
     * in the JVM. This endpoint is the only one: the provider isn't registered with {@link Security}, so nothing else
     * picks it up by name.
     */
    static final String DELEGATED_TASKS_PROPERTY = "org.bouncycastle.jsse.server.enableDelegatedTasks";

    // Not registered with java.security.Security: only the collector ingest endpoint uses it. The provider looks up its
    // primitives in the JCA default order, so symmetric ciphers keep the JRE's accelerated implementations.
    private static final Provider TLS_PROVIDER = new BouncyCastleJsseProvider();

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

        // The TLS provider takes its nonce generator from the BouncyCastle provider's "DEFAULT" SecureRandom. The
        // server registers that provider at startup (CmdLineTool).
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            throw new IllegalStateException("The BouncyCastle security provider isn't registered, but the TLS provider "
                    + "of the collector ingest endpoint needs it");
        }

        final String delegatedTasks = System.getProperty(DELEGATED_TASKS_PROPERTY);
        // Like the provider: it takes "true" in any case, unpadded, as true and anything else as false
        if (!"true".equalsIgnoreCase(delegatedTasks)) {
            LOG.warn("The system property <{}> is <{}> instead of <true>, so the collector ingest endpoint checks "
                            + "client certificates, including database lookups, on the network threads. This can "
                            + "delay data on other collector connections.",
                    DELEGATED_TASKS_PROPERTY, delegatedTasks);
        }
    }

    /**
     * Creates an {@link SslHandler} for the OTLP server endpoint:
     * <ul>
     *   <li>The BouncyCastle TLS provider, TLS 1.3 and the key exchange groups {@link #KEY_EXCHANGE_GROUPS} only</li>
     *   <li>The OTLP server certificate and private key for server identity</li>
     *   <li>Client authentication required (mTLS)</li>
     *   <li>The signing cert as the trust anchor for validating client certificates</li>
     * </ul>
     * The TLS engine performs client-certificate validation
     * ({@link CollectorCaTrustManager#checkClientTrusted}) as a delegated task; passing the executor
     * to {@code newHandler} makes Netty run those tasks — including any MongoDB-backed instance
     * binding lookup — off the event loop.
     *
     * @param alloc the allocator for the new handler
     * @return an {@link SslHandler} configured for mTLS with off-loop handshake task execution
     */
    public SslHandler newServerSslHandler(ByteBufAllocator alloc) throws SSLException {
        // The Collector only has access to the CA cert, so we need to have the intermediate signing cert
        // in the key cert chain.
        //
        // We deliberately build a new SSL context for every connection instead of reusing one. A shared context
        // would allow session resumption, which skips the client certificate checks. We chose the safer option
        // and accept the performance cost.
        final SslHandler handler = SslContextBuilder.forServer(keyManager)
                .sslProvider(SslProvider.JDK)
                .sslContextProvider(TLS_PROVIDER)
                .protocols(TLS_PROTOCOL)
                .clientAuth(ClientAuth.REQUIRE)
                .trustManager(trustManager)
                .build()
                .newHandler(alloc, certVerificationExecutor);
        final SSLEngine engine = handler.engine();
        final SSLParameters parameters = engine.getSSLParameters();
        parameters.setNamedGroups(KEY_EXCHANGE_GROUPS.toArray(String[]::new));
        engine.setSSLParameters(parameters);
        return handler;
    }
}
