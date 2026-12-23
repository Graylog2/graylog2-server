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
package org.graylog.datanode.bootstrap.preflight;

import jakarta.annotation.Nonnull;
import org.assertj.core.api.Assertions;
import org.graylog.datanode.DatanodeTestUtils;
import org.graylog.datanode.configuration.DatanodeKeystore;
import org.graylog.datanode.opensearch.CsrRequester;
import org.graylog2.plugin.certificates.RenewalPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

class DataNodeCertRenewalPeriodicalTest {

    private Path tempDir;

    @BeforeEach
    void setUp(@TempDir Path tempDir) {
        this.tempDir = tempDir;
    }

    @Test
    void testAlreadyExpired() throws Exception {
        final DatanodeKeystore datanodeKeystore = datanodeKeystore(Duration.ofNanos(1));
        final CsrRequester csrRequester = Mockito.mock(CsrRequester.class);
        final DataNodeCertRenewalPeriodical periodical = new DataNodeCertRenewalPeriodical(
                datanodeKeystore,
                autoRenewalPolicy("PT1M"),
                csrRequester,
                () -> false,
                false,
                Set.of("my-hostname")
        );
        periodical.doRun();
        Mockito.verify(csrRequester, Mockito.times(1)).triggerCertificateSigningRequest();
    }


    @Test
    void testExpiringSoon() throws Exception {
        final DatanodeKeystore datanodeKeystore = datanodeKeystore(Duration.ofMinutes(1));
        final CsrRequester csrRequester = Mockito.mock(CsrRequester.class);
        final DataNodeCertRenewalPeriodical periodical = new DataNodeCertRenewalPeriodical(
                datanodeKeystore,
                autoRenewalPolicy("PT1M"),
                csrRequester,
                () -> false,
                false,
                Set.of("my-hostname"));
        periodical.doRun();
        Mockito.verify(csrRequester, Mockito.times(1)).triggerCertificateSigningRequest();
    }

    @Test
    void testHostnameChanged() throws Exception {
        final DatanodeKeystore datanodeKeystore = datanodeKeystore(Duration.ofDays(30));
        final CsrRequester csrRequester = Mockito.mock(CsrRequester.class);
        final DataNodeCertRenewalPeriodical periodical = new DataNodeCertRenewalPeriodical(
                datanodeKeystore,
                autoRenewalPolicy("PT1M"),
                csrRequester,
                () -> false,
                false,
                Set.of("my-new-unexpected-hostname"));

        periodical.doRun();
        Mockito.verify(csrRequester, Mockito.times(1)).triggerCertificateSigningRequest();
    }

    @Test
    void testPublishHostChanged() throws Exception {
        final DatanodeKeystore datanodeKeystore = datanodeKeystore(Duration.ofDays(30));
        final CsrRequester csrRequester = Mockito.mock(CsrRequester.class);
        // hostname is unchanged and still matches an existing SAN, but the publish host was newly
        // set/changed to something not covered by the currently signed certificate.
        final DataNodeCertRenewalPeriodical periodical = new DataNodeCertRenewalPeriodical(
                datanodeKeystore,
                autoRenewalPolicy("PT1M"),
                csrRequester,
                () -> false,
                false,
                Set.of("my-hostname", "10.100.100.93"));

        periodical.doRun();
        Mockito.verify(csrRequester, Mockito.times(1)).triggerCertificateSigningRequest();
    }

    @Test
    void testPublishHostIPv6NotChanged() throws Exception {
        // configured using the compressed literal, as an operator would write it
        final String configuredPublishHost = "2001:db8::1";
        final DatanodeKeystore datanodeKeystore = datanodeKeystore(Duration.ofDays(30), List.of(configuredPublishHost));
        final CsrRequester csrRequester = Mockito.mock(CsrRequester.class);

        // the certificate's SAN is decoded by the JVM into its expanded form, e.g. "2001:db8:0:0:0:0:0:1",
        // which must still be recognised as the same address as the configured compressed literal above.
        Assertions.assertThat(datanodeKeystore.getSubjectAlternativeNames()).doesNotContain(configuredPublishHost);

        final DataNodeCertRenewalPeriodical periodical = new DataNodeCertRenewalPeriodical(
                datanodeKeystore,
                autoRenewalPolicy("PT1M"),
                csrRequester,
                () -> false,
                false,
                Set.of("my-hostname", configuredPublishHost));

        periodical.doRun();
        Mockito.verify(csrRequester, Mockito.never()).triggerCertificateSigningRequest();
    }


    @Test
    void testNodeNameChanged() throws Exception {
        final DatanodeKeystore datanodeKeystore = datanodeKeystore(Duration.ofDays(30));
        final CsrRequester csrRequester = Mockito.mock(CsrRequester.class);
        final DataNodeCertRenewalPeriodical periodical = new DataNodeCertRenewalPeriodical(
                datanodeKeystore,
                autoRenewalPolicy("PT1M"),
                csrRequester,
                () -> false,
                false,
                Set.of("my-hostname", "my-node-name"));

        periodical.doRun();
        Mockito.verify(csrRequester, Mockito.times(1)).triggerCertificateSigningRequest();
    }

    @Test
    void testNodeNameNotChanged() throws Exception {
        final DatanodeKeystore datanodeKeystore = datanodeKeystore(Duration.ofDays(30), List.of("my-node-name"));
        final CsrRequester csrRequester = Mockito.mock(CsrRequester.class);
        final DataNodeCertRenewalPeriodical periodical = new DataNodeCertRenewalPeriodical(
                datanodeKeystore,
                autoRenewalPolicy("PT1M"),
                csrRequester,
                () -> false,
                false,
                Set.of("my-hostname", "my-node-name"));

        periodical.doRun();
        Mockito.verify(csrRequester, Mockito.never()).triggerCertificateSigningRequest();
    }

    @Test
    void testExpiringInFarFuture() throws Exception {
        final DatanodeKeystore datanodeKeystore = datanodeKeystore(Duration.ofDays(30));
        final CsrRequester csrRequester = Mockito.mock(CsrRequester.class);
        final DataNodeCertRenewalPeriodical periodical = new DataNodeCertRenewalPeriodical(datanodeKeystore, autoRenewalPolicy("P3M"), csrRequester, () -> false, false, Set.of("my-hostname"));
        periodical.doRun();
        Mockito.verify(csrRequester, Mockito.never()).triggerCertificateSigningRequest();
    }

    @Test
    void testUserProvidedCertificates() throws Exception {
        final DatanodeKeystore datanodeKeystore = datanodeKeystore(Duration.ofNanos(1));
        final CsrRequester csrRequester = Mockito.mock(CsrRequester.class);
        final DataNodeCertRenewalPeriodical periodical = new DataNodeCertRenewalPeriodical(
                datanodeKeystore,
                autoRenewalPolicy("PT1M"),
                csrRequester,
                () -> false,
                true,
                Set.of("my-hostname"));
        periodical.doRun();
        Mockito.verify(csrRequester, Mockito.never()).triggerCertificateSigningRequest();
    }

    @Nonnull
    private static Supplier<RenewalPolicy> autoRenewalPolicy(String duration) {
        return () -> new RenewalPolicy(RenewalPolicy.Mode.AUTOMATIC, duration);
    }


    private DatanodeKeystore datanodeKeystore(Duration certValidity) throws Exception {
        return datanodeKeystore(certValidity, List.of("second-hostname"));
    }

    private DatanodeKeystore datanodeKeystore(Duration certValidity, List<String> altNames) throws Exception {
        return DatanodeTestUtils.signedDatanodeKeystore(tempDir, certValidity, altNames);
    }
}
