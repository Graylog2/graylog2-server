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
package org.graylog2.lookup.adapters;

import com.codahale.metrics.MetricRegistry;
import org.graylog2.lookup.adapters.dnslookup.DnsLookupAdapterConfiguration;
import org.graylog2.lookup.adapters.dnslookup.DnsLookupType;
import org.graylog2.lookup.adapters.dnslookup.FakeDnsServer;
import org.graylog2.lookup.dto.DataAdapterDto;
import org.graylog2.plugin.lookup.LookupResult;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class DnsLookupDataAdapterTest {
    private static FakeDnsServer dnsServer;

    private final MetricRegistry metricRegistry = new MetricRegistry();
    private DnsLookupDataAdapter adapter;

    @BeforeAll
    static void startDnsServer() throws InterruptedException {
        dnsServer = new FakeDnsServer();
    }

    @AfterAll
    static void stopDnsServer() {
        dnsServer.close();
    }

    @AfterEach
    void stopAdapter() {
        if (adapter != null) {
            adapter.stopAsync().awaitTerminated();
        }
    }

    @Test
    void addressAndIpv6LookupReturnsIpv4AnswersWhenAaaaRecordIsMissing() {
        final LookupResult result = lookup(DnsLookupType.A_AAAA, "dual.graylog.test");

        assertThat(result.hasError()).isFalse();
        assertThat(result.singleValue()).isEqualTo("10.0.0.1");
        assertThat(errorCount()).isZero();
    }

    @ParameterizedTest
    @CsvSource({"A, missing.graylog.test", "AAAA, missing.graylog.test", "A_AAAA, missing.graylog.test", "AAAA, dual.graylog.test", "AAAA, alias.graylog.test"})
    void missingRecordIsAnEmptyResultWithoutError(DnsLookupType lookupType, String host) {
        final LookupResult result = lookup(lookupType, host);

        assertThat(result.hasError()).isFalse();
        assertThat(result.isEmpty()).isTrue();
        assertThat(result.cacheTTL()).isEqualTo(5000);
        assertThat(errorCount()).isZero();
    }

    @ParameterizedTest
    @CsvSource({"AAAA, broken.graylog.test", "AAAA, refused.graylog.test", "A_AAAA, refused.graylog.test", "AAAA, truncated.graylog.test", "AAAA, flaky.graylog.test", "A_AAAA, recovering.graylog.test", "AAAA, refusedalias.graylog.test", "A_AAAA, refusedalias.graylog.test", "AAAA, referral.graylog.test"})
    void serverErrorIsAnError(DnsLookupType lookupType, String host) {
        final LookupResult result = lookup(lookupType, host);

        assertThat(result.hasError()).isTrue();
        assertThat(errorCount()).isEqualTo(1);
    }

    private LookupResult lookup(DnsLookupType lookupType, String key) {
        final DnsLookupDataAdapter.Config config = DnsLookupDataAdapter.Config.builder()
                .type(DnsLookupDataAdapter.NAME)
                .lookupType(lookupType)
                .serverIps(dnsServer.address())
                .requestTimeout(500)
                .cacheTTLOverrideEnabled(false)
                .build();
        final DataAdapterDto dto = DataAdapterDto.builder()
                .id("dns-adapter-id").name("dns").title("DNS").description("DNS")
                .config(config)
                .build();

        adapter = new DnsLookupDataAdapter(dto, metricRegistry, new DnsLookupAdapterConfiguration());
        adapter.startAsync().awaitRunning();
        return adapter.get(key);
    }

    private long errorCount() {
        return metricRegistry.counter(MetricRegistry.name(DnsLookupDataAdapter.class, "dns-adapter-id", "errors")).getCount();
    }
}
