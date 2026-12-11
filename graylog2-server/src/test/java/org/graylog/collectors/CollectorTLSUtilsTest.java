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

import com.google.common.util.concurrent.MoreExecutors;
import io.netty.bootstrap.Bootstrap;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.buffer.UnpooledByteBufAllocator;
import io.netty.channel.Channel;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.local.LocalAddress;
import io.netty.channel.local.LocalChannel;
import io.netty.channel.local.LocalIoHandler;
import io.netty.channel.local.LocalServerChannel;
import io.netty.handler.ssl.SslHandler;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.asn1.x509.KeyPurposeId;
import org.bouncycastle.asn1.x509.KeyUsage;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;
import org.graylog.security.pki.Algorithm;
import org.graylog.security.pki.CertificateBuilder;
import org.graylog.security.pki.CertificateEntry;
import org.graylog.security.pki.PemUtils;
import org.graylog.testing.TestClocks;
import org.graylog2.security.encryption.EncryptedValueService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLEngineResult;
import javax.net.ssl.SSLException;
import java.nio.ByteBuffer;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Runs collector ingest TLS handshakes between an in-memory client engine and the server engine that
 * {@link CollectorTLSUtils} configures. The client uses the BouncyCastle TLS provider: like the Go TLS stack of
 * collectors, and unlike the JRE's TLS implementation before Java 21.0.14, it supports hybrid key exchange.
 */
class CollectorTLSUtilsTest {
    private static final String COLLECTOR_UID = "test-agent";
    private static final String SERVER_NAME = "cluster-id";
    private static final Duration VALIDITY = Duration.ofDays(365);
    private static final Clock CLOCK = TestClocks.fixedEpoch();

    private final EncryptedValueService encryptedValueService = new EncryptedValueService("1234567890abcdef");
    private final CertificateBuilder certBuilder = new CertificateBuilder(encryptedValueService, "Test", CLOCK);

    private CertificateEntry ca;
    private CertificateEntry signing;
    private CertificateEntry server;
    private CollectorCaCache caCache;
    private CertBindingResolver certBindingResolver;
    // The threads the trust manager looked up client certificate bindings on
    private final List<String> bindingLookupThreads = new CopyOnWriteArrayList<>();

    @BeforeAll
    static void applyServerStartupSettings() {
        CollectorTlsTestJvm.apply();
    }

    @BeforeEach
    void setUp() throws Exception {
        ca = certBuilder.createRootCa("Test CA", Algorithm.ED25519, VALIDITY);
        signing = certBuilder.createIntermediateCa("Test Signing", ca, VALIDITY);
        server = certBuilder.createEndEntityCert("Test Server", signing, KeyUsage.digitalSignature,
                KeyPurposeId.id_kp_serverAuth, VALIDITY, List.of(SERVER_NAME));

        caCache = mock(CollectorCaCache.class);
        when(caCache.getCa()).thenReturn(cacheEntry(ca));
        when(caCache.getSigning()).thenReturn(cacheEntry(signing));
        when(caCache.getServer()).thenReturn(cacheEntry(server));
        final var signingSki = PemUtils.extractSubjectKeyIdentifier(PemUtils.parseCertificate(signing.certificate())).orElseThrow();
        when(caCache.getBySubjectKeyIdentifier(signingSki)).thenReturn(Optional.of(cacheEntry(signing)));

        certBindingResolver = mock(CertBindingResolver.class);
        when(certBindingResolver.resolve(any())).thenAnswer(invocation -> {
            bindingLookupThreads.add(Thread.currentThread().getName());
            return Optional.of(COLLECTOR_UID);
        });
    }

    @Test
    void completesHandshakeWithClientDefaults() throws Exception {
        final var client = client(signing);

        final var result = handshake(tlsUtils(), client);

        assertThat(result.protocol()).isEqualTo("TLSv1.3");
        assertThat(result.serverChain()).containsExactly(server.fingerprint(), signing.fingerprint());
        assertThat(result.clientCert()).isEqualTo(client.cert.fingerprint());
    }

    @ParameterizedTest
    @ValueSource(strings = {"X25519MLKEM768", "SecP256r1MLKEM768", "SecP384r1MLKEM1024"})
    void completesHandshakeWithEachHybridGroupAlone(String group) throws Exception {
        final var client = client(signing).namedGroups(group);

        assertThat(handshake(tlsUtils(), client).protocol()).isEqualTo("TLSv1.3");
    }

    @Test
    void rejectsClientsWithoutAHybridGroup() throws Exception {
        final var client = client(signing).namedGroups("x25519", "secp256r1", "secp384r1", "MLKEM1024");

        assertThatThrownBy(() -> handshake(tlsUtils(), client)).isInstanceOf(SSLException.class);
    }

    @Test
    void rejectsTls12() throws Exception {
        final var client = client(signing).protocols("TLSv1.2");

        assertThatThrownBy(() -> handshake(tlsUtils(), client)).isInstanceOf(SSLException.class);
        // TLS 1.2 has no hybrid groups, so the group alone would reject it as well
        assertThat(tlsUtils().newServerSslHandler(UnpooledByteBufAllocator.DEFAULT).engine().getEnabledProtocols())
                .containsExactly("TLSv1.3");
    }

    @Test
    void rejectsClientsWithoutCert() throws Exception {
        final var client = client(signing).withoutCert();

        assertThatThrownBy(() -> handshake(tlsUtils(), client)).isInstanceOf(SSLException.class);
    }

    @Test
    void rejectsClientCertsOfAnotherCa() throws Exception {
        final var foreignCa = certBuilder.createRootCa("Foreign CA", Algorithm.ED25519, VALIDITY);
        final var foreignSigning = certBuilder.createIntermediateCa("Foreign Signing", foreignCa, VALIDITY);

        assertThatThrownBy(() -> handshake(tlsUtils(), client(foreignSigning))).isInstanceOf(SSLException.class);
        assertThat(bindingLookupThreads).as("rejected before the binding lookup").isEmpty();
    }

    @Test
    void checksClientCertsOnTheVerificationExecutor() throws Exception {
        // A real handshake through Netty: the TLS provider hands the client certificate checks out as delegated tasks,
        // and the server's SslHandler runs them on the executor CollectorTLSUtils gets, not on the event loop.
        final var verificationExecutor = Executors.newSingleThreadExecutor(r -> new Thread(r, "cert-verification"));
        final var eventLoops = new MultiThreadIoEventLoopGroup(2, LocalIoHandler.newFactory());
        try {
            final var tlsUtils = tlsUtils(caCache, verificationExecutor);
            final var serverSsl = new AtomicReference<SslHandler>();
            final var address = new LocalAddress(CollectorTLSUtilsTest.class);
            new ServerBootstrap().group(eventLoops).channel(LocalServerChannel.class)
                    .childHandler(new ChannelInitializer<Channel>() {
                        @Override
                        protected void initChannel(Channel channel) throws Exception {
                            serverSsl.set(tlsUtils.newServerSslHandler(channel.alloc()));
                            channel.pipeline().addLast(serverSsl.get());
                        }
                    })
                    .bind(address).sync();
            final var clientSsl = new SslHandler(client(signing).engine());
            new Bootstrap().group(eventLoops).channel(LocalChannel.class).handler(clientSsl).connect(address).sync();

            clientSsl.handshakeFuture().sync();
            // With TLS 1.3, the client is done before the server has checked the client certificate
            serverSsl.get().handshakeFuture().sync();
        } finally {
            eventLoops.shutdownGracefully().sync();
            verificationExecutor.shutdownNow();
        }

        assertThat(bindingLookupThreads).containsExactly("cert-verification");
    }

    @Test
    void rejectsServerIdentityAsJdkObjects() throws Exception {
        // The BouncyCastle TLS provider recognizes Ed25519 by the algorithm name "Ed25519"; JDK objects say "EdDSA".
        // This is why CollectorCaCache converts the objects from PemUtils.
        final var jdkCache = mock(CollectorCaCache.class);
        when(jdkCache.getServer()).thenReturn(jdkCacheEntry(server));
        when(jdkCache.getSigning()).thenReturn(jdkCacheEntry(signing));
        assertThat(jdkCache.getServer().privateKey().getAlgorithm()).isEqualTo("EdDSA");

        assertThatThrownBy(() -> handshake(tlsUtils(jdkCache, MoreExecutors.directExecutor()), client(signing)))
                .isInstanceOf(SSLException.class);
    }

    private CollectorTLSUtils tlsUtils() {
        return tlsUtils(caCache, MoreExecutors.directExecutor());
    }

    private CollectorTLSUtils tlsUtils(CollectorCaCache keyCache, Executor verificationExecutor) {
        return new CollectorTLSUtils(new CollectorCaKeyManager(keyCache),
                new CollectorCaTrustManager(caCache, certBindingResolver, CLOCK),
                verificationExecutor);
    }

    // Like the entries of CollectorCaCache
    private CollectorCaCache.CacheEntry cacheEntry(CertificateEntry entry) throws Exception {
        final var jdkEntry = jdkCacheEntry(entry);
        final var key = new JcaPEMKeyConverter().setProvider(new BouncyCastleProvider())
                .getPrivateKey(PrivateKeyInfo.getInstance(jdkEntry.privateKey().getEncoded()));
        final var cert = new JcaX509CertificateConverter().setProvider(new BouncyCastleProvider())
                .getCertificate(new X509CertificateHolder(jdkEntry.cert().getEncoded()));
        return new CollectorCaCache.CacheEntry(key, cert, entry.fingerprint());
    }

    private CollectorCaCache.CacheEntry jdkCacheEntry(CertificateEntry entry) throws Exception {
        return new CollectorCaCache.CacheEntry(
                PemUtils.parsePrivateKey(encryptedValueService.decrypt(entry.privateKey())),
                PemUtils.parseCertificate(entry.certificate()),
                entry.fingerprint());
    }

    private Client client(CertificateEntry issuer) throws Exception {
        final var cert = certBuilder.createEndEntityCert(COLLECTOR_UID, issuer, KeyUsage.digitalSignature,
                KeyPurposeId.id_kp_clientAuth, VALIDITY);
        return new Client(cert, issuer);
    }

    private record Result(List<String> serverChain, String clientCert, String protocol) {
    }

    private Result handshake(CollectorTLSUtils tlsUtils, Client client) throws Exception {
        final var serverEngine = tlsUtils.newServerSslHandler(UnpooledByteBufAllocator.DEFAULT).engine();
        final var clientEngine = client.engine();

        final int size = 4 * Math.max(clientEngine.getSession().getPacketBufferSize(), serverEngine.getSession().getPacketBufferSize());
        final var clientToServer = ByteBuffer.allocate(size);
        final var serverToClient = ByteBuffer.allocate(size);
        final var clientApp = ByteBuffer.allocate(size);
        final var serverApp = ByteBuffer.allocate(size);

        clientEngine.beginHandshake();
        serverEngine.beginHandshake();
        for (int i = 0; i < 100 && !(isDone(clientEngine) && isDone(serverEngine)); i++) {
            step(clientEngine, serverToClient, clientToServer, clientApp);
            step(serverEngine, clientToServer, serverToClient, serverApp);
        }
        assertThat(isDone(clientEngine) && isDone(serverEngine)).as("handshake finished").isTrue();

        final var serverChain = Arrays.stream(clientEngine.getSession().getPeerCertificates())
                .map(cert -> fingerprint((X509Certificate) cert))
                .toList();
        final var clientCert = fingerprint((X509Certificate) serverEngine.getSession().getPeerCertificates()[0]);
        return new Result(serverChain, clientCert, serverEngine.getSession().getProtocol());
    }

    private static String fingerprint(X509Certificate cert) {
        try {
            return PemUtils.computeFingerprint(cert);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean isDone(SSLEngine engine) {
        return engine.getHandshakeStatus() == SSLEngineResult.HandshakeStatus.NOT_HANDSHAKING;
    }

    /**
     * Advances the engine by one step, like an SslHandler would.
     */
    private void step(SSLEngine engine, ByteBuffer in, ByteBuffer out, ByteBuffer app) throws SSLException {
        switch (engine.getHandshakeStatus()) {
            case NEED_TASK -> {
                Runnable task;
                while ((task = engine.getDelegatedTask()) != null) {
                    task.run();
                }
            }
            case NEED_WRAP -> engine.wrap(ByteBuffer.allocate(0), out);
            case NEED_UNWRAP, NEED_UNWRAP_AGAIN -> {
                in.flip();
                engine.unwrap(in, app);
                in.compact();
            }
            default -> {
            }
        }
    }

    private final class Client {
        private final CertificateEntry cert;
        private final CertificateEntry issuer;
        private boolean withCert = true;
        private String[] namedGroups;
        private String[] protocols = {"TLSv1.3"};

        private Client(CertificateEntry cert, CertificateEntry issuer) {
            this.cert = cert;
            this.issuer = issuer;
        }

        Client namedGroups(String... groups) {
            this.namedGroups = groups;
            return this;
        }

        Client protocols(String... protocols) {
            this.protocols = protocols;
            return this;
        }

        Client withoutCert() {
            this.withCert = false;
            return this;
        }

        SSLEngine engine() throws Exception {
            final var caCert = PemUtils.parseCertificate(ca.certificate());
            final var context = withCert
                    ? CollectorTlsTestClients.sslContext(caCert, SERVER_NAME, CLOCK.instant(),
                            PemUtils.parsePrivateKey(encryptedValueService.decrypt(cert.privateKey())),
                            PemUtils.parseCertificate(cert.certificate()),
                            PemUtils.parseCertificate(issuer.certificate()))
                    : CollectorTlsTestClients.sslContext(caCert, SERVER_NAME, CLOCK.instant());
            final var engine = context.createSSLEngine();
            engine.setUseClientMode(true);
            final var parameters = engine.getSSLParameters();
            parameters.setProtocols(protocols);
            if (namedGroups != null) {
                parameters.setNamedGroups(namedGroups);
            }
            engine.setSSLParameters(parameters);
            return engine;
        }
    }
}
