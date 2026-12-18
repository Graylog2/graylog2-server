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
package org.graylog2.inputs.transports;

import com.google.common.eventbus.EventBus;
import com.google.common.net.InetAddresses;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import org.awaitility.Awaitility;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x500.X500NameBuilder;
import org.bouncycastle.asn1.x500.style.BCStyle;
import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.asn1.x509.GeneralNames;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.graylog2.plugin.InputFailureRecorder;
import org.graylog2.plugin.LocalMetricRegistry;
import org.graylog2.plugin.configuration.Configuration;
import org.graylog2.plugin.inputs.MessageInput;
import org.graylog2.plugin.inputs.MisfireException;
import org.graylog2.plugin.journal.RawMessage;
import org.graylog2.plugin.system.SimpleNodeId;
import org.graylog2.security.encryption.EncryptedValueService;
import org.graylog2.shared.SuppressForbidden;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Isolated;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import javax.annotation.Nullable;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.io.IOException;
import java.io.StringWriter;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.cert.CertPathBuilderException;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.graylog2.shared.utilities.StringUtils.f;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Testcontainers
@ExtendWith(MockitoExtension.class)
@Isolated("Modifies the JVM-wide SSLContext")
@SuppressForbidden("Builds test certificates and requests the PKI core does not issue")
class AmqpTransportIT {
    private static final DockerImageName IMAGE = DockerImageName.parse("rabbitmq:4.0-management-alpine");

    private static final String CA_FILE = "/etc/rabbitmq/tls/ca.pem";
    private static final String CERT_FILE = "/etc/rabbitmq/tls/server.pem";
    private static final String KEY_FILE = "/etc/rabbitmq/tls/server-key.pem";
    private static final String TLS_CONFIG = f("""
            listeners.ssl.default = 5671
            ssl_options.cacertfile = %s
            ssl_options.certfile = %s
            ssl_options.keyfile = %s
            ssl_options.verify = verify_none
            ssl_options.fail_if_no_peer_cert = false
            """, CA_FILE, CERT_FILE, KEY_FILE);

    // The host that clients use to connect to the brokers.
    private static final String BROKER_HOST = DockerClientFactory.instance().dockerHostIpAddress();
    private static final String MISMATCHING_HOSTNAME = "does-not-match.invalid";

    // Not in the JVM trust store, so the broker certificates are untrusted by default.
    private static final TestCertificate CA = createCertificate("AMQP test CA", null, null);

    // Accepts plaintext connections, and TLS connections with a certificate that matches the broker host.
    @Container
    private static final RabbitMQContainer RABBITMQ = tlsBroker(BROKER_HOST);

    // Accepts TLS connections with a certificate that doesn't match the broker host.
    @Container
    private static final RabbitMQContainer RABBITMQ_MISMATCHING_CERT = tlsBroker(MISMATCHING_HOSTNAME);

    protected static final String QUEUE_NAME = "test-queue";
    protected static final String QUEUE_NAME_PASSIVE = "test-queue-passive";

    private static final byte[] MESSAGE_BODY = UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8);

    @Captor
    ArgumentCaptor<RawMessage> messageCaptor;

    @Captor
    ArgumentCaptor<Throwable> failureCaptor;

    @Mock
    InputFailureRecorder inputFailureRecorder;

    private final List<AmqpTransport> transports = new ArrayList<>();

    @AfterEach
    void tearDown() {
        // A transport that fails to connect retries until it is stopped.
        transports.forEach(AmqpTransport::stop);
    }

    @Test
    void consumerWithActiveQueueDeclaration() throws Exception {
        final var input = launchTransport(QUEUE_NAME, false);

        publishOnceQueueExists(RABBITMQ, QUEUE_NAME);

        assertMessageProcessed(input);
    }

    @Test
    void consumerWithPassiveQueueDeclaration() throws Exception {
        try (Connection connection = rabbitMQConnectionFactory().newConnection(); Channel channel = connection.createChannel()) {
            // simulate the case of an existing queue with custom settings, which would cause a conflict when using
            // active queue declaration. The queue is durable, because newer brokers reject transient queues that
            // are not exclusive.
            channel.queueDeclare(QUEUE_NAME_PASSIVE, true, false, false, Map.of("x-max-length", 1000));

            assertThat(queueExists(connection, QUEUE_NAME_PASSIVE)).isTrue();

            channel.basicPublish("", QUEUE_NAME_PASSIVE, null, MESSAGE_BODY);
        }

        final var input = launchTransport(QUEUE_NAME_PASSIVE, true);

        assertMessageProcessed(input);
    }

    @Test
    void tlsWithSkipVerifyConnectsToBrokerWithUntrustedCertificateAndMismatchingHostname() throws Exception {
        final String queueName = randomQueueName();
        final Map<String, Object> config = tlsConfiguration(RABBITMQ_MISMATCHING_CERT, queueName);
        config.put(AmqpTransport.CK_TLS_SKIP_VERIFY, true);

        final var input = launchTransport(config);

        publishOnceQueueExists(RABBITMQ_MISMATCHING_CERT, queueName);

        assertMessageProcessed(input);
    }

    @Test
    void tlsSkipsVerificationByDefault() throws Exception {
        final String queueName = randomQueueName();
        // Inputs created before the setting existed don't have it and must keep working.
        final Map<String, Object> config = tlsConfiguration(RABBITMQ_MISMATCHING_CERT, queueName);
        assertThat(config).doesNotContainKey(AmqpTransport.CK_TLS_SKIP_VERIFY);

        final var input = launchTransport(config);

        publishOnceQueueExists(RABBITMQ_MISMATCHING_CERT, queueName);

        assertMessageProcessed(input);
    }

    @Test
    void tlsWithVerificationRejectsUntrustedCertificate() throws Exception {
        final var input = launchTransport(verifyingTlsConfiguration(RABBITMQ, randomQueueName()));

        assertTlsHandshakeFailure(input);
        // The certificate chain doesn't lead to a trusted CA.
        assertThat(failureCaptor.getValue()).isInstanceOf(CertPathBuilderException.class);
    }

    @Test
    void tlsWithVerificationConnectsToBrokerWithTrustedCertificateAndMatchingHostname() throws Exception {
        final String queueName = randomQueueName();

        withTrustedCa(() -> {
            final var input = launchTransport(verifyingTlsConfiguration(RABBITMQ, queueName));

            publishOnceQueueExists(RABBITMQ, queueName);

            assertMessageProcessed(input);
        });
    }

    @Test
    void tlsWithVerificationRejectsTrustedCertificateWithMismatchingHostname() throws Exception {
        withTrustedCa(() -> {
            final var input = launchTransport(verifyingTlsConfiguration(RABBITMQ_MISMATCHING_CERT, randomQueueName()));

            assertTlsHandshakeFailure(input);
            // The certificate chain is trusted, but the certificate is for another host.
            assertThat(failureCaptor.getValue()).isInstanceOf(CertificateException.class);
        });
    }

    private void assertMessageProcessed(MessageInput input) {
        verify(input, timeout(5_000).times(1)).processRawMessage(messageCaptor.capture());

        assertThat(messageCaptor.getValue()).isNotNull().satisfies(rawMessage -> {
            assertThat(rawMessage.getId()).isNotNull();
            assertThat(rawMessage.getPayload()).isEqualTo(MESSAGE_BODY);
        });
    }

    private void assertTlsHandshakeFailure(MessageInput input) {
        // InputFailureRecorder#setFailing is synchronized, and a mock keeps that. verify() with a timeout would hold
        // the lock while it waits, so the transport couldn't record the failure until the timeout has passed.
        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> verify(inputFailureRecorder, atLeastOnce()).setFailing(
                        eq(AmqpTransport.class),
                        eq(AmqpTransport.TLS_HANDSHAKE_FAILED_MESSAGE),
                        failureCaptor.capture()
                ));
        verify(inputFailureRecorder, never()).setRunning();
        verify(input, never()).processRawMessage(any());
    }

    private static void publishOnceQueueExists(RabbitMQContainer broker, String queueName) throws Exception {
        try (Connection connection = rabbitMQConnectionFactory(broker).newConnection()) {
            // wait for our active queue declaration to happen
            Awaitility.await()
                    .atMost(Duration.ofMillis(5_000))
                    .untilAsserted(() -> assertThat(queueExists(connection, queueName)).isTrue());

            try (Channel channel = connection.createChannel()) {
                channel.basicPublish("", queueName, null, MESSAGE_BODY);
            }
        }
    }

    private MessageInput launchTransport(String queueName, boolean passiveQueue) throws MisfireException {
        final Map<String, Object> config = configuration(RABBITMQ, queueName);
        config.put(AmqpTransport.CK_QUEUE_DECLARE_PASSIVE, passiveQueue);
        return launchTransport(config);
    }

    private MessageInput launchTransport(Map<String, Object> config) throws MisfireException {
        final var transport = new AmqpTransport(
                new Configuration(config),
                new EventBus(),
                new LocalMetricRegistry(),
                new SimpleNodeId("node-1"),
                new EncryptedValueService(UUID.randomUUID().toString())
        );
        transports.add(transport);

        final var input = mock(MessageInput.class);
        when(input.getId()).thenReturn("TEST-ID");
        transport.launch(input, inputFailureRecorder);
        return input;
    }

    private static Map<String, Object> configuration(RabbitMQContainer broker, String queueName) {
        final Map<String, Object> config = new HashMap<>();
        config.put(AmqpTransport.CK_HOSTNAME, broker.getHost());
        config.put(AmqpTransport.CK_PORT, broker.getAmqpPort());
        config.put(AmqpTransport.CK_USERNAME, broker.getAdminUsername());
        config.put(AmqpTransport.CK_PASSWORD, broker.getAdminPassword());
        config.put(AmqpTransport.CK_VHOST, "/");
        config.put(AmqpTransport.CK_PREFETCH, 100);
        config.put(AmqpTransport.CK_PARALLEL_QUEUES, 1);
        config.put(AmqpTransport.CK_QUEUE, queueName);
        config.put(AmqpTransport.CK_QUEUE_DECLARE_PASSIVE, false);
        return config;
    }

    private static Map<String, Object> tlsConfiguration(RabbitMQContainer broker, String queueName) {
        final Map<String, Object> config = configuration(broker, queueName);
        config.put(AmqpTransport.CK_PORT, broker.getAmqpsPort());
        config.put(AmqpTransport.CK_TLS, true);
        return config;
    }

    private static Map<String, Object> verifyingTlsConfiguration(RabbitMQContainer broker, String queueName) {
        final Map<String, Object> config = tlsConfiguration(broker, queueName);
        config.put(AmqpTransport.CK_TLS_SKIP_VERIFY, false);
        return config;
    }

    private static String randomQueueName() {
        return f("test-queue-%s", UUID.randomUUID());
    }

    private static ConnectionFactory rabbitMQConnectionFactory() {
        return rabbitMQConnectionFactory(RABBITMQ);
    }

    // Connects without TLS.
    private static ConnectionFactory rabbitMQConnectionFactory(RabbitMQContainer broker) {
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost(broker.getHost());
        factory.setPort(broker.getAmqpPort());
        return factory;
    }

    private static boolean queueExists(Connection connection, String queueName) throws IOException, TimeoutException {
        // The broker closes the channel if the queue doesn't exist, so every check needs its own channel.
        try (Channel channel = connection.createChannel()) {
            channel.queueDeclarePassive(queueName);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * Runs the given code with a JVM default {@link SSLContext} that trusts the test CA. AMQP inputs verify the
     * broker certificate with the JVM default {@link SSLContext}.
     */
    private static void withTrustedCa(ThrowingRunnable runnable) throws Exception {
        final KeyStore trustStore = KeyStore.getInstance(KeyStore.getDefaultType());
        trustStore.load(null, null);
        trustStore.setCertificateEntry("ca", CA.certificate());
        final TrustManagerFactory trustManagerFactory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trustManagerFactory.init(trustStore);
        final SSLContext sslContext = SSLContext.getInstance("TLS");
        sslContext.init(null, trustManagerFactory.getTrustManagers(), null);

        final SSLContext originalDefault = SSLContext.getDefault();
        SSLContext.setDefault(sslContext);
        try {
            runnable.run();
        } finally {
            SSLContext.setDefault(originalDefault);
        }
    }

    private static RabbitMQContainer tlsBroker(String certificateHost) {
        final TestCertificate serverCertificate = createCertificate(certificateHost, CA, certificateHost);

        return new RabbitMQContainer(IMAGE)
                .withCopyToContainer(Transferable.of(toPem(CA.certificate()), 0644), CA_FILE)
                .withCopyToContainer(Transferable.of(toPem(serverCertificate.certificate()), 0644), CERT_FILE)
                .withCopyToContainer(Transferable.of(toPem(serverCertificate.privateKey()), 0644), KEY_FILE)
                .withCopyToContainer(Transferable.of(TLS_CONFIG, 0644), "/etc/rabbitmq/conf.d/90-tls.conf");
    }

    /**
     * Creates a certificate that is valid for one day.
     *
     * @param commonName the common name of the certificate subject
     * @param issuer     the CA that signs the certificate, or null to create a self-signed CA certificate
     * @param host       the DNS name or IP address to add as subject alternative name, or null to add none
     */
    private static TestCertificate createCertificate(String commonName, @Nullable TestCertificate issuer, @Nullable String host) {
        try {
            final KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance("RSA");
            keyPairGenerator.initialize(2048);
            final KeyPair keyPair = keyPairGenerator.generateKeyPair();

            final X500Name subject = new X500NameBuilder(BCStyle.INSTANCE).addRDN(BCStyle.CN, commonName).build();
            final X500Name issuerName = issuer == null
                    ? subject
                    : X500Name.getInstance(issuer.certificate().getSubjectX500Principal().getEncoded());
            final PrivateKey signingKey = issuer == null ? keyPair.getPrivate() : issuer.privateKey();

            final Instant now = Instant.now();
            final JcaX509v3CertificateBuilder builder = new JcaX509v3CertificateBuilder(
                    issuerName,
                    new BigInteger(64, new SecureRandom()).add(BigInteger.ONE),
                    Date.from(now.minus(Duration.ofHours(1))),
                    Date.from(now.plus(Duration.ofDays(1))),
                    subject,
                    keyPair.getPublic()
            );
            if (issuer == null) {
                builder.addExtension(Extension.basicConstraints, true, new BasicConstraints(true));
            }
            if (host != null) {
                // Hostname verification requires an IP address to be listed as IP address, not as DNS name.
                final int nameType = InetAddresses.isInetAddress(host) ? GeneralName.iPAddress : GeneralName.dNSName;
                builder.addExtension(Extension.subjectAlternativeName, false, new GeneralNames(new GeneralName(nameType, host)));
            }

            final ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").build(signingKey);
            final X509Certificate certificate = new JcaX509CertificateConverter().getCertificate(builder.build(signer));
            return new TestCertificate(certificate, keyPair.getPrivate());
        } catch (Exception e) {
            throw new IllegalStateException("Couldn't create test certificate", e);
        }
    }

    private static String toPem(Object object) {
        final StringWriter writer = new StringWriter();
        try (JcaPEMWriter pemWriter = new JcaPEMWriter(writer)) {
            pemWriter.writeObject(object);
        } catch (IOException e) {
            throw new IllegalStateException("Couldn't write PEM", e);
        }
        return writer.toString();
    }

    private record TestCertificate(X509Certificate certificate, PrivateKey privateKey) {
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }
}
