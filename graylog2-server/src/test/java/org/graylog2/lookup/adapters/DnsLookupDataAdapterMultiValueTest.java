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
import org.apache.commons.beanutils.PropertyUtils;
import org.graylog2.lookup.adapters.dnslookup.DnsLookupAdapterConfiguration;
import org.graylog2.lookup.adapters.dnslookup.DnsLookupType;
import org.graylog2.lookup.adapters.dnslookup.FakeDnsServer;
import org.graylog2.lookup.dto.DataAdapterDto;
import org.graylog2.plugin.lookup.LookupResult;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DnsLookupDataAdapterMultiValueTest {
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
    void addressMultiValueEntriesAreReadableByFieldName() throws Exception {
        final LookupResult result = lookup(DnsLookupType.A, "dual.graylog.test");

        final Object entry = ((List<?>) result.multiValue().get("results")).getFirst();
        assertThat(PropertyUtils.getProperty(entry, "ip_address")).isEqualTo("10.0.0.1");
        assertThat(PropertyUtils.getProperty(entry, "dns_ttl")).isEqualTo(60L);
    }

    @Test
    void combinedAddressMultiValueEntriesAreReadableByFieldName() {
        final LookupResult result = lookup(DnsLookupType.A_AAAA, "both.graylog.test");

        assertThat(result.multiValue().get("results")).isEqualTo(List.of(
                Map.of("ip_address", "10.0.0.1", "ip_version", "IPv4", "dns_ttl", 60L),
                Map.of("ip_address", "2001:db8:0:0:0:0:0:1", "ip_version", "IPv6", "dns_ttl", 120L)));
    }

    @Test
    void textMultiValueEntriesAreReadableByFieldName() throws Exception {
        final LookupResult result = lookup(DnsLookupType.TXT, "txt.graylog.test");

        final Object entry = ((List<?>) result.multiValue().get("raw_results")).getFirst();
        assertThat((String) PropertyUtils.getProperty(entry, "value")).startsWith("graylog");
        assertThat(PropertyUtils.getProperty(entry, "dns_ttl")).isEqualTo(300L);
    }

    private LookupResult lookup(DnsLookupType lookupType, String key) {
        final DnsLookupDataAdapter.Config config = DnsLookupDataAdapter.Config.builder()
                .type(DnsLookupDataAdapter.NAME)
                .lookupType(lookupType)
                .serverIps(dnsServer.address())
                .requestTimeout(5000)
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
}
