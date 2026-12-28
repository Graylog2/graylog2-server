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
package org.graylog.datanode.bootstrap.preflight.inits;

import org.graylog.datanode.Configuration;
import org.graylog.datanode.DatanodeTestUtils;
import org.graylog.datanode.bootstrap.preflight.DatanodeCertReceiver;
import org.graylog.datanode.bootstrap.preflight.LegacyDatanodeKeystoreProvider;
import org.graylog.datanode.configuration.DatanodeKeystore;
import org.graylog.datanode.opensearch.CsrRequester;
import org.graylog2.plugin.certificates.RenewalPolicy;
import org.graylog2.plugin.cluster.ClusterConfigService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DatanodeKeystoreInitServiceTest {

    @TempDir
    Path tempDir;

    private DatanodeKeystore datanodeKeystore;
    private CsrRequester csrRequester;
    private DatanodeCertReceiver certReceiver;
    private ClusterConfigService clusterConfigService;

    @BeforeEach
    void setUp() throws Exception {
        // a certificate signed by the CA, already expired
        datanodeKeystore = DatanodeTestUtils.signedDatanodeKeystore(tempDir, Duration.ZERO, List.of());
        csrRequester = mock(CsrRequester.class);
        certReceiver = mock(DatanodeCertReceiver.class);
        clusterConfigService = mock(ClusterConfigService.class);
        when(clusterConfigService.get(RenewalPolicy.class)).thenReturn(new RenewalPolicy(RenewalPolicy.Mode.AUTOMATIC, "P30D"));
    }

    @Test
    @Timeout(30)
    void renewsExpiredCertificate() throws Exception {
        doAnswer(invocation -> {
            DatanodeTestUtils.signCertificate(datanodeKeystore, Duration.ofDays(30), List.of());
            return null;
        }).when(certReceiver).pollCertificate();

        initService(Map.of()).runInit();

        verify(csrRequester).triggerCertificateSigningRequest();
    }

    @Test
    @Timeout(30) // a renewal would wait for the new certificate forever
    void doesNotRenewCertificateIfUserProvidedCertificatesAreConfigured() throws Exception {
        initService(Map.of(
                "transport_certificate", "transport.p12",
                "transport_certificate_password", "password",
                "http_certificate", "http.p12",
                "http_certificate_password", "password"
        )).runInit();

        verify(csrRequester, never()).triggerCertificateSigningRequest();
        verify(certReceiver, never()).pollCertificate();
    }

    private DatanodeKeystoreInitService initService(Map<String, String> properties) throws Exception {
        final Configuration configuration = DatanodeTestUtils.datanodeConfiguration(properties, tempDir);
        return new DatanodeKeystoreInitService(datanodeKeystore, mock(LegacyDatanodeKeystoreProvider.class), csrRequester,
                certReceiver, clusterConfigService, configuration);
    }
}
