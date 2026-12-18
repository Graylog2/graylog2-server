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
package org.graylog.collectors.opamp.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.eventbus.EventBus;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.pkcs.PKCS10CertificationRequest;
import org.bouncycastle.pkcs.jcajce.JcaPKCS10CertificationRequestBuilder;
import org.graylog.collectors.CollectorCaService;
import org.graylog.collectors.CollectorInstanceService;
import org.graylog.collectors.CollectorsConfig;
import org.graylog.collectors.CollectorsConfigService;
import org.graylog.collectors.db.CollectorInstanceDTO;
import org.graylog.collectors.opamp.IssuedCertificate;
import org.graylog.collectors.opamp.transport.OpAmpAuthContext;
import org.graylog.grn.GRNRegistry;
import org.graylog.security.pki.CertificateEntry;
import org.graylog.security.pki.CertificateService;
import org.graylog.security.pki.PemUtils;
import org.graylog.security.pki.VerifiedCsr;
import org.graylog.testing.TestClocks;
import org.graylog.testing.cluster.ClusterConfigServiceExtension;
import org.graylog.testing.mongodb.MongoDBExtension;
import org.graylog.testing.mongodb.MongoDBTestService;
import org.graylog2.bindings.providers.MongoJackObjectMapperProvider;
import org.graylog2.configuration.HttpConfiguration;
import org.graylog2.database.MongoCollections;
import org.graylog2.events.ClusterEventBus;
import org.graylog2.jackson.InputConfigurationBeanDeserializerModifier;
import org.graylog2.plugin.cluster.ClusterConfigService;
import org.graylog2.plugin.cluster.ClusterIdService;
import org.graylog2.security.encryption.EncryptedValueService;
import org.graylog2.shared.SuppressForbidden;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.graylog2.web.customization.CustomizationConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.Date;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MongoDBExtension.class)
@ExtendWith(ClusterConfigServiceExtension.class)
@SuppressForbidden("Builds test certificates and requests the PKI core does not issue")
class AgentTokenServiceTest {
    private static final String TEST_CLUSTER_ID = "test-cluster-id-12345";

    private CertificateService certificateService;
    private CollectorCaService collectorCaService;
    private CollectorInstanceService collectorInstanceService;
    private AgentTokenService agentTokenService;
    private CollectorsConfigService collectorsConfigService;
    private Clock clock = TestClocks.fixedEpoch();

    @BeforeEach
    void setUp(MongoDBTestService mongodb, ClusterConfigService clusterConfigService) {
        final EncryptedValueService encryptedValueService = new EncryptedValueService("1234567890abcdef");
        final ObjectMapper objectMapper = new ObjectMapperProvider(
                ObjectMapperProvider.class.getClassLoader(),
                Collections.emptySet(),
                encryptedValueService,
                GRNRegistry.createWithBuiltinTypes(),
                InputConfigurationBeanDeserializerModifier.withoutConfig()
        ).get();

        final MongoCollections mongoCollections = new MongoCollections(
                new MongoJackObjectMapperProvider(objectMapper),
                mongodb.mongoConnection()
        );
        certificateService = new CertificateService(mongoCollections, encryptedValueService, CustomizationConfig.empty(), clock);
        final var clusterIdService = mock(ClusterIdService.class);
        when(clusterIdService.getString()).thenReturn(TEST_CLUSTER_ID);
        collectorInstanceService = new CollectorInstanceService(mongoCollections, new ClusterEventBus(), clock);
        final var httpConfiguration = mock(HttpConfiguration.class);
        when(httpConfiguration.getHttpExternalUri()).thenReturn(java.net.URI.create("https://localhost:443/"));
        collectorsConfigService = new CollectorsConfigService(clusterConfigService, httpConfiguration, new EventBus());
        collectorCaService = new CollectorCaService(certificateService, clusterIdService, collectorsConfigService, clock);
        agentTokenService = new AgentTokenService(collectorInstanceService, collectorsConfigService, clock);
    }

    private void initConfig() {
        initConfig(collectorCaService.initializeCa());
    }

    private void initConfig(CollectorCaService.CaHierarchy hierarchy) {
        collectorsConfigService.save(configBuilder(hierarchy).build());
    }

    private void initConfig(Duration agentTokenMaxLifetime) {
        collectorsConfigService.save(configBuilder(collectorCaService.initializeCa())
                .agentTokenMaxLifetime(agentTokenMaxLifetime)
                .build());
    }

    private CollectorsConfig.Builder configBuilder(CollectorCaService.CaHierarchy hierarchy) {
        return CollectorsConfig.createDefaultBuilder("localhost")
                .caCertId(hierarchy.caCert().id())
                .signingCertId(hierarchy.signingCert().id())
                .otlpServerCertId(hierarchy.otlpServerCert().id());
    }

    private record EnrolledAgent(KeyPair keyPair, String certFingerprint, String instanceUid) {
    }

    /**
     * Generates an agent key pair, signs a CSR with the enrollment CA, and enrolls a collector instance with the
     * resulting certificate. Requires an initialized config (see {@link #initConfig()}).
     */
    private EnrolledAgent enrollAgent(String instanceUid) throws Exception {
        final CertificateEntry enrollmentCa = collectorCaService.getSigningCert();

        // Generate agent key pair and CSR (use Ed25519 to match CA)
        final KeyPair agentKeyPair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        final byte[] csrPem = createCsrPem("CN=test-agent", agentKeyPair, "Ed25519");

        // Sign CSR with enrollment CA - need to create a CertificateEntry from the signed X509Certificate
        final VerifiedCsr parsedCsr = PemUtils.parseCsr(new String(csrPem, StandardCharsets.UTF_8));
        final X509Certificate signedCert = certificateService.builder().signCsr(parsedCsr, enrollmentCa, "test-agent", Duration.ofDays(365));
        final String certFingerprint = PemUtils.computeFingerprint(signedCert);
        final String certPem = PemUtils.toPem(signedCert);

        // Save agent with cert
        final CollectorInstanceDTO collectorInstanceDTO = collectorInstanceService.enroll(
                instanceUid,
                "507f1f77bcf86cd799439012", // Valid 24-char hex ObjectId
                new IssuedCertificate(certFingerprint, certPem, signedCert.getNotAfter().toInstant(), enrollmentCa.id()),
                "000000000000000000000000"
        );

        return new EnrolledAgent(agentKeyPair, certFingerprint, collectorInstanceDTO.instanceUid());
    }

    /**
     * Creates a JWT builder pre-populated with the agent's x5t#S256 header, subject, issued-at, and signing key.
     * Callers add an expiration (or leave it out) and call {@code compact()}.
     */
    private JwtBuilder tokenBuilder(EnrolledAgent agent) {
        return Jwts.builder()
                .header()
                .add("typ", "agent+jwt")
                .add("x5t#S256", PemUtils.fingerprintToX5t(agent.certFingerprint()))
                .and()
                .subject(agent.instanceUid())
                .issuedAt(Date.from(Instant.now(clock)))
                .signWith(agent.keyPair().getPrivate());
    }

    @Test
    void validateAgentTokenReturnsIdentifiedForValidToken() throws Exception {
        initConfig();
        final EnrolledAgent agent = enrollAgent("test-instance-uid");

        final String agentToken = tokenBuilder(agent)
                .expiration(Date.from(Instant.now(clock).plus(5, ChronoUnit.MINUTES)))
                .compact();

        final Optional<OpAmpAuthContext.Identified> result = agentTokenService.validateAgentToken(
                agentToken, OpAmpAuthContext.Transport.HTTP);

        assertThat(result).isPresent();
        assertThat(result.get().instanceUid()).isEqualTo("test-instance-uid");
        assertThat(result.get().transport()).isEqualTo(OpAmpAuthContext.Transport.HTTP);
    }

    @Test
    void validateAgentTokenReturnsEmptyForMissingExpiration() throws Exception {
        initConfig();
        final EnrolledAgent agent = enrollAgent("test-instance-uid");

        // No expiration claim at all. JJWT alone accepts such tokens indefinitely, so this must be rejected
        // by our own expiration-required check.
        final String agentToken = tokenBuilder(agent).compact();

        assertThat(agentTokenService.validateAgentToken(agentToken, OpAmpAuthContext.Transport.HTTP)).isEmpty();
    }

    @Test
    void validateAgentTokenReturnsEmptyWhenExpirationExceedsMaxLifetime() throws Exception {
        initConfig();
        final EnrolledAgent agent = enrollAgent("test-instance-uid");

        // One second beyond the default 1-hour cap
        final String agentToken = tokenBuilder(agent)
                .expiration(Date.from(Instant.now(clock).plus(1, ChronoUnit.HOURS).plusSeconds(1)))
                .compact();

        assertThat(agentTokenService.validateAgentToken(agentToken, OpAmpAuthContext.Transport.HTTP)).isEmpty();
    }

    @Test
    void validateAgentTokenAcceptsExpirationExactlyAtMaxLifetime() throws Exception {
        initConfig();
        final EnrolledAgent agent = enrollAgent("test-instance-uid");

        // Exactly at the default 1-hour cap: accepted (only strictly-later expirations are rejected)
        final String agentToken = tokenBuilder(agent)
                .expiration(Date.from(Instant.now(clock).plus(1, ChronoUnit.HOURS)))
                .compact();

        assertThat(agentTokenService.validateAgentToken(agentToken, OpAmpAuthContext.Transport.HTTP)).isPresent();
    }

    @Test
    void validateAgentTokenRespectsConfiguredMaxLifetime() throws Exception {
        initConfig(Duration.ofMinutes(10));
        final EnrolledAgent agent = enrollAgent("test-instance-uid");

        // Exceeds the custom 10-minute cap, but would pass the 1-hour default
        final String tooLong = tokenBuilder(agent)
                .expiration(Date.from(Instant.now(clock).plus(30, ChronoUnit.MINUTES)))
                .compact();
        assertThat(agentTokenService.validateAgentToken(tooLong, OpAmpAuthContext.Transport.HTTP)).isEmpty();

        // Within the custom cap
        final String withinCap = tokenBuilder(agent)
                .expiration(Date.from(Instant.now(clock).plus(5, ChronoUnit.MINUTES)))
                .compact();
        assertThat(agentTokenService.validateAgentToken(withinCap, OpAmpAuthContext.Transport.HTTP)).isPresent();
    }

    @Test
    void validateAgentTokenReturnsEmptyForUnknownFingerprint() throws Exception {
        initConfig();

        // Generate agent key pair (not enrolled)
        final KeyPair agentKeyPair = KeyPairGenerator.getInstance("EC").generateKeyPair();

        // Create agent JWT with unknown fingerprint (using x5t#S256 format)
        // Use a valid base64url-encoded 32-byte value that won't match any agent
        final String unknownX5t = PemUtils.fingerprintToX5t("sha256:0000000000000000000000000000000000000000000000000000000000000000");
        final String agentToken = Jwts.builder()
                .header()
                .add("typ", "agent+jwt")
                .add("x5t#S256", unknownX5t)
                .and()
                .subject("unknown-agent")
                .issuedAt(Date.from(Instant.now()))
                .expiration(Date.from(Instant.now().plus(1, ChronoUnit.HOURS)))
                .signWith(agentKeyPair.getPrivate())
                .compact();

        // Validate
        final Optional<OpAmpAuthContext.Identified> result = agentTokenService.validateAgentToken(
                agentToken, OpAmpAuthContext.Transport.HTTP);

        assertThat(result).isEmpty();
    }

    @Test
    void validateAgentTokenReturnsEmptyForMissingX5tHeader() throws Exception {
        // Generate agent key pair
        final KeyPair agentKeyPair = KeyPairGenerator.getInstance("EC").generateKeyPair();

        // Create agent JWT without x5t#S256 header
        final String agentToken = Jwts.builder()
                .header()
                .add("typ", "agent+jwt")
                .and()
                .subject("agent")
                .issuedAt(Date.from(Instant.now()))
                .expiration(Date.from(Instant.now().plus(1, ChronoUnit.HOURS)))
                .signWith(agentKeyPair.getPrivate())
                .compact();

        // Validate
        final Optional<OpAmpAuthContext.Identified> result = agentTokenService.validateAgentToken(
                agentToken, OpAmpAuthContext.Transport.HTTP);

        assertThat(result).isEmpty();
    }

    @Test
    void validateAgentTokenReturnsEmptyForInvalidSignature() throws Exception {
        initConfig();
        final EnrolledAgent agent = enrollAgent("test-instance-uid-2");

        // Create JWT signed with a DIFFERENT key
        final KeyPair differentKeyPair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        final String agentToken = tokenBuilder(new EnrolledAgent(differentKeyPair, agent.certFingerprint(), agent.instanceUid()))
                .expiration(Date.from(Instant.now(clock).plus(5, ChronoUnit.MINUTES)))
                .compact();

        // Validate - should fail because signature doesn't match certificate's public key
        final Optional<OpAmpAuthContext.Identified> result = agentTokenService.validateAgentToken(
                agentToken, OpAmpAuthContext.Transport.HTTP);

        assertThat(result).isEmpty();
    }


    private byte[] createCsrPem(String subject, KeyPair keyPair, String algorithm) throws Exception {
        final X500Name x500Name = new X500Name(subject);
        final ContentSigner signer = new JcaContentSignerBuilder(algorithm)
                .build(keyPair.getPrivate());
        final PKCS10CertificationRequest csr = new JcaPKCS10CertificationRequestBuilder(x500Name, keyPair.getPublic())
                .build(signer);

        final StringWriter writer = new StringWriter();
        try (JcaPEMWriter pemWriter = new JcaPEMWriter(writer)) {
            pemWriter.writeObject(csr);
        }
        return writer.toString().getBytes(StandardCharsets.UTF_8);
    }
}
