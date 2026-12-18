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

import org.graylog.security.pki.Algorithms;
import org.graylog.security.pki.CaProfile;
import org.graylog.security.pki.CertificateIssuer;
import org.graylog.security.pki.GeneratedCertificate;
import org.graylog.security.pki.IssuanceRejectedException;
import org.graylog.security.pki.IssuanceRequest;
import org.graylog.security.pki.SubjectName;
import org.graylog2.security.TrustManagerAndSocketFactoryProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.net.ssl.SSLContext;
import javax.net.ssl.X509TrustManager;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClientCertSslContextFactoryTest {
    private static final CertificateIssuer ISSUER = new CertificateIssuer(Clock.systemUTC());
    private static final GeneratedCertificate CA = ISSUER.createRootCa(
            CaProfile.withPathLength(Algorithms.ECDSA_P384, 0, Duration.ofDays(1)), SubjectName.cn("test-ca"));

    private TrustManagerAndSocketFactoryProvider trustManagerAndSocketFactoryProvider;

    @BeforeEach
    void setUp() throws Exception {
        this.trustManagerAndSocketFactoryProvider = mock(TrustManagerAndSocketFactoryProvider.class);
        when(trustManagerAndSocketFactoryProvider.getTrustManager()).thenReturn(mock(X509TrustManager.class));
    }

    @Test
    void returnsEmptyWhenNoCaConfigured() {
        final CaKeystore caKeystore = mock(CaKeystore.class);
        when(caKeystore.exists()).thenReturn(false);

        final ClientCertSslContextFactory factory = new ClientCertSslContextFactoryImpl(caKeystore, trustManagerAndSocketFactoryProvider);

        assertThat(factory.buildClientCertSslContext("anyone", Duration.ofMinutes(1))).isEmpty();
    }

    @Test
    void adminNameGetsTheAdminCertificate() {
        final CaKeystore caKeystore = issuingCaKeystore();
        final ClientCertSslContextFactory factory = new ClientCertSslContextFactoryImpl(caKeystore, trustManagerAndSocketFactoryProvider);

        factory.buildClientCertSslContext("graylog-admin", Duration.ofMinutes(15));

        verify(caKeystore).issueOpensearchAdminCertificate();
        verify(caKeystore, never()).issueRestClientCertificate(any(), any());
    }

    @Test
    void adminCertificateHasOneLifetimeOnly() {
        final CaKeystore caKeystore = issuingCaKeystore();
        final ClientCertSslContextFactory factory = new ClientCertSslContextFactoryImpl(caKeystore, trustManagerAndSocketFactoryProvider);

        assertThatThrownBy(() -> factory.buildClientCertSslContext("graylog-admin", Duration.ofHours(1)))
                .isInstanceOf(IssuanceRejectedException.class);
        verify(caKeystore, never()).issueOpensearchAdminCertificate();
    }

    @Test
    void otherNamesGetARestClientCertificate() {
        final CaKeystore caKeystore = issuingCaKeystore();
        final ClientCertSslContextFactory factory = new ClientCertSslContextFactoryImpl(caKeystore, trustManagerAndSocketFactoryProvider);

        factory.buildClientCertSslContext("someone", Duration.ofHours(2));

        verify(caKeystore).issueRestClientCertificate("someone", Duration.ofHours(2));
        verify(caKeystore, never()).issueOpensearchAdminCertificate();
    }

    @Test
    void returnsUsableSslContext() {
        final ClientCertSslContextFactory factory = new ClientCertSslContextFactoryImpl(issuingCaKeystore(), trustManagerAndSocketFactoryProvider);

        final Optional<SSLContext> sslContext = factory.buildClientCertSslContext("graylog-admin", Duration.ofMinutes(15));

        // Successfully obtaining a socket factory means the underlying KeyManager + TrustManager
        // were initialized correctly (key/cert match, init params valid).
        assertThat(sslContext).hasValueSatisfying(sslC -> assertThat(sslC.getSocketFactory()).isNotNull());
        assertThat(sslContext).hasValueSatisfying(sslC -> assertThat(sslC.getProtocol()).isEqualTo("TLS"));
    }

    private static CaKeystore issuingCaKeystore() {
        final CaKeystore caKeystore = mock(CaKeystore.class);
        when(caKeystore.exists()).thenReturn(true);
        when(caKeystore.issueOpensearchAdminCertificate()).thenAnswer(inv -> ISSUER.issue(DataNodeProfiles.OPENSEARCH_ADMIN,
                CA.asIssuer(), IssuanceRequest.of(DataNodeProfiles.OPENSEARCH_ADMIN_LIFETIME)));
        when(caKeystore.issueRestClientCertificate(any(), any())).thenAnswer(inv -> ISSUER.issue(DataNodeProfiles.REST_CLIENT,
                CA.asIssuer(), IssuanceRequest.of(SubjectName.cn(inv.getArgument(0)), inv.getArgument(1))));
        return caKeystore;
    }
}
