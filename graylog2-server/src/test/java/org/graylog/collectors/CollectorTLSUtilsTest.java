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
import io.netty.buffer.UnpooledByteBufAllocator;
import jakarta.annotation.Nullable;
import org.bouncycastle.asn1.x509.KeyPurposeId;
import org.bouncycastle.asn1.x509.KeyUsage;
import org.bouncycastle.jsse.provider.BouncyCastleJsseProvider;
import org.graylog.security.pki.Algorithm;
import org.graylog.security.pki.CertificateBuilder;
import org.graylog.security.pki.CertificateEntry;
import org.graylog.security.pki.PemUtils;
import org.graylog.testing.TestClocks;
import org.graylog2.security.encryption.EncryptedValueService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLEngineResult;
import javax.net.ssl.SSLException;
import javax.net.ssl.X509ExtendedKeyManager;
import javax.net.ssl.X509ExtendedTrustManager;
import java.io.ByteArrayInputStream;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.security.KeyFactory;
import java.security.Principal;
import java.security.PrivateKey;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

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
    private static final Duration VALIDITY = Duration.ofDays(365);

    // Set while the test runs a delegated task of an engine
    private static final ThreadLocal<Boolean> IN_DELEGATED_TASK = ThreadLocal.withInitial(() -> false);

    private final EncryptedValueService encryptedValueService = new EncryptedValueService("1234567890abcdef");
    private final CertificateBuilder certBuilder = new CertificateBuilder(encryptedValueService, "Test", TestClocks.fixedEpoch());

    private CertificateEntry signing;
    private CertificateEntry server;
    private CollectorCaCache caCache;
    private CertBindingResolver certBindingResolver;
    private final List<Boolean> bindingLookupsInDelegatedTask = new ArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        final var ca = certBuilder.createRootCa("Test CA", Algorithm.ED25519, VALIDITY);
        signing = certBuilder.createIntermediateCa("Test Signing", ca, VALIDITY);
        server = certBuilder.createEndEntityCert("Test Server", signing, KeyUsage.digitalSignature,
                KeyPurposeId.id_kp_serverAuth, VALIDITY, List.of("cluster-id"));

        caCache = mock(CollectorCaCache.class);
        when(caCache.getCa()).thenReturn(cacheEntry(ca));
        when(caCache.getSigning()).thenReturn(cacheEntry(signing));
        when(caCache.getServer()).thenReturn(cacheEntry(server));
        final var signingSki = PemUtils.extractSubjectKeyIdentifier(PemUtils.parseCertificate(signing.certificate())).orElseThrow();
        when(caCache.getBySubjectKeyIdentifier(signingSki)).thenReturn(Optional.of(cacheEntry(signing)));

        certBindingResolver = mock(CertBindingResolver.class);
        when(certBindingResolver.resolve(any())).thenAnswer(invocation -> {
            bindingLookupsInDelegatedTask.add(IN_DELEGATED_TASK.get());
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

    @Test
    void completesHandshakeWithTheHybridGroupOnly() throws Exception {
        final var client = client(signing).namedGroups(CollectorTLSUtils.KEY_EXCHANGE_GROUP);

        assertThat(handshake(tlsUtils(), client).protocol()).isEqualTo("TLSv1.3");
    }

    @Test
    void rejectsClientsWithoutTheHybridGroup() throws Exception {
        final var client = client(signing).namedGroups("x25519", "secp256r1", "SecP256r1MLKEM768");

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
        assertThat(bindingLookupsInDelegatedTask).as("rejected before the binding lookup").isEmpty();
    }

    @Test
    void checksClientCertsInDelegatedTasks() throws Exception {
        final var result = handshake(tlsUtils(), client(signing));

        assertThat(System.getProperty(CollectorTLSUtils.DELEGATED_TASKS_PROPERTY)).isEqualTo("true");
        assertThat(result.serverDelegatedTasks()).isPositive();
        assertThat(bindingLookupsInDelegatedTask).containsExactly(true);
    }

    @Test
    void rejectsServerIdentityAsJdkObjects() throws Exception {
        // The BouncyCastle TLS provider recognizes Ed25519 by the algorithm name "Ed25519"; JDK objects say "EdDSA".
        // This is why PemUtils decodes with BouncyCastle.
        final var jdkCache = mock(CollectorCaCache.class);
        when(jdkCache.getServer()).thenReturn(jdkCacheEntry(server));
        when(jdkCache.getSigning()).thenReturn(jdkCacheEntry(signing));
        final var tlsUtils = new CollectorTLSUtils(new CollectorCaKeyManager(jdkCache),
                new CollectorCaTrustManager(caCache, certBindingResolver, TestClocks.fixedEpoch()),
                MoreExecutors.directExecutor());
        assertThat(jdkCache.getServer().privateKey().getAlgorithm()).isEqualTo("EdDSA");

        assertThatThrownBy(() -> handshake(tlsUtils, client(signing))).isInstanceOf(SSLException.class);
    }

    private CollectorTLSUtils tlsUtils() {
        return new CollectorTLSUtils(new CollectorCaKeyManager(caCache),
                new CollectorCaTrustManager(caCache, certBindingResolver, TestClocks.fixedEpoch()),
                MoreExecutors.directExecutor());
    }

    private CollectorCaCache.CacheEntry cacheEntry(CertificateEntry entry) throws Exception {
        return new CollectorCaCache.CacheEntry(
                PemUtils.parsePrivateKey(encryptedValueService.decrypt(entry.privateKey())),
                PemUtils.parseCertificate(entry.certificate()),
                entry.fingerprint());
    }

    private CollectorCaCache.CacheEntry jdkCacheEntry(CertificateEntry entry) throws Exception {
        final var bcEntry = cacheEntry(entry);
        final var key = KeyFactory.getInstance("Ed25519", "SunEC")
                .generatePrivate(new PKCS8EncodedKeySpec(bcEntry.privateKey().getEncoded()));
        final var cert = (X509Certificate) CertificateFactory.getInstance("X.509", "SUN")
                .generateCertificate(new ByteArrayInputStream(bcEntry.cert().getEncoded()));
        return new CollectorCaCache.CacheEntry(key, cert, entry.fingerprint());
    }

    private Client client(CertificateEntry issuer) throws Exception {
        final var cert = certBuilder.createEndEntityCert(COLLECTOR_UID, issuer, KeyUsage.digitalSignature,
                KeyPurposeId.id_kp_clientAuth, VALIDITY);
        return new Client(cert, PemUtils.parsePrivateKey(encryptedValueService.decrypt(cert.privateKey())),
                new X509Certificate[]{PemUtils.parseCertificate(cert.certificate()), PemUtils.parseCertificate(issuer.certificate())});
    }

    private record Result(List<String> serverChain, String clientCert, String protocol, int serverDelegatedTasks) {
    }

    private static Result handshake(CollectorTLSUtils tlsUtils, Client client) throws Exception {
        final var serverEngine = tlsUtils.newServerSslHandler(UnpooledByteBufAllocator.DEFAULT).engine();
        final var clientEngine = client.engine();

        final int size = 4 * Math.max(clientEngine.getSession().getPacketBufferSize(), serverEngine.getSession().getPacketBufferSize());
        final var clientToServer = ByteBuffer.allocate(size);
        final var serverToClient = ByteBuffer.allocate(size);
        final var clientApp = ByteBuffer.allocate(size);
        final var serverApp = ByteBuffer.allocate(size);

        clientEngine.beginHandshake();
        serverEngine.beginHandshake();
        int serverDelegatedTasks = 0;
        for (int i = 0; i < 100 && !(isDone(clientEngine) && isDone(serverEngine)); i++) {
            step(clientEngine, serverToClient, clientToServer, clientApp);
            serverDelegatedTasks += step(serverEngine, clientToServer, serverToClient, serverApp);
        }
        assertThat(isDone(clientEngine) && isDone(serverEngine)).as("handshake finished").isTrue();

        final var serverChain = Arrays.stream(clientEngine.getSession().getPeerCertificates())
                .map(cert -> fingerprint((X509Certificate) cert))
                .toList();
        final var clientCert = fingerprint((X509Certificate) serverEngine.getSession().getPeerCertificates()[0]);
        return new Result(serverChain, clientCert, serverEngine.getSession().getProtocol(), serverDelegatedTasks);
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
     *
     * @return the number of delegated tasks the engine asked to run
     */
    private static int step(SSLEngine engine, ByteBuffer in, ByteBuffer out, ByteBuffer app) throws SSLException {
        int tasks = 0;
        switch (engine.getHandshakeStatus()) {
            case NEED_TASK -> {
                Runnable task;
                while ((task = engine.getDelegatedTask()) != null) {
                    IN_DELEGATED_TASK.set(true);
                    try {
                        task.run();
                    } finally {
                        IN_DELEGATED_TASK.set(false);
                    }
                    tasks++;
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
        return tasks;
    }

    private static final class Client {
        private final CertificateEntry cert;
        private final PrivateKey key;
        private final X509Certificate[] chain;
        private boolean withCert = true;
        private String[] namedGroups;
        private String[] protocols = {"TLSv1.3"};

        private Client(CertificateEntry cert, PrivateKey key, X509Certificate[] chain) {
            this.cert = cert;
            this.key = key;
            this.chain = chain;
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
            final var context = SSLContext.getInstance("TLS", new BouncyCastleJsseProvider());
            context.init(withCert ? new X509ExtendedKeyManager[]{new ClientKeyManager(key, chain)} : null,
                    new X509ExtendedTrustManager[]{new AcceptAllTrustManager()}, null);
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

    private static final class ClientKeyManager extends X509ExtendedKeyManager {
        private static final String ALIAS = "collector";
        private final PrivateKey key;
        private final X509Certificate[] chain;

        ClientKeyManager(PrivateKey key, X509Certificate[] chain) {
            this.key = key;
            this.chain = chain;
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

    private static final class AcceptAllTrustManager extends X509ExtendedTrustManager {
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
        public void checkClientTrusted(X509Certificate[] chain, String authType) {
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType) {
        }

        @Override
        public X509Certificate[] getAcceptedIssuers() {
            return new X509Certificate[0];
        }
    }
}
