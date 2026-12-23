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
package org.graylog.plugins.threatintel.adapters.bitdefender;

import com.codahale.metrics.MetricRegistry;
import com.google.common.io.Resources;
import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;
import okhttp3.Headers;
import okhttp3.OkHttpClient;
import org.graylog.plugins.threatintel.tools.AdapterDisabledException;
import org.graylog2.plugin.lookup.LookupCachePurge;
import org.graylog2.plugin.lookup.LookupResult;
import org.graylog2.security.encryption.EncryptedValueService;
import org.graylog2.web.customization.CustomizationConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class BitdefenderIpBlocklistDataAdapterTest {
    private static final String TOKEN = "test-token";

    private final EncryptedValueService encryptedValueService = new EncryptedValueService("1234567890abcdefghijklmnopqrstuvwxyz");
    private MockWebServer server;

    @BeforeEach
    void setUp() throws IOException {
        server = new MockWebServer();
        server.start();
    }

    @AfterEach
    void tearDown() {
        server.close();
    }

    private static String fixture(String name) throws IOException {
        return Resources.toString(Resources.getResource(BitdefenderIpBlocklistDataAdapterTest.class, name), StandardCharsets.UTF_8);
    }

    private BitdefenderIpBlocklistDataAdapter adapter(boolean withToken) {
        final BitdefenderIpBlocklistDataAdapter.Config.Builder config = new BitdefenderIpBlocklistDataAdapter.Descriptor(CustomizationConfig.empty())
                .defaultConfiguration().toBuilder()
                .apiUrl(server.url("/network/blocklist").toString())
                .minReputationScore(80);
        if (withToken) {
            config.apiToken(encryptedValueService.encrypt(TOKEN));
        }
        return new BitdefenderIpBlocklistDataAdapter("id", "blocklist-test", config.build(), new MetricRegistry(),
                encryptedValueService, new OkHttpClient());
    }

    @Test
    void parsesJsonLines() throws IOException {
        final Map<String, BitdefenderIpBlocklistDataAdapter.Entry> entries =
                BitdefenderIpBlocklistDataAdapter.parseBlocklist(new StringReader(fixture("blocklist.jsonl")));

        assertThat(entries).hasSize(3).containsKeys("192.0.2.1", "192.0.2.254", "2001:db8::42");
        assertThat(entries.get("192.0.2.1").tags()).containsExactly("CommandInjection", "AccessAttempt", "Phishing");
        assertThat(entries.get("192.0.2.1").ipReputationScore()).isEqualTo(89);
        assertThat(entries.get("2001:db8::42").confidence()).isNull();
    }

    @Test
    void parsesCsvAndRawFormats() throws IOException {
        final Map<String, BitdefenderIpBlocklistDataAdapter.Entry> csv =
                BitdefenderIpBlocklistDataAdapter.parseBlocklist(new StringReader(fixture("blocklist.csv")));
        assertThat(csv).hasSize(2);
        assertThat(csv.get("203.0.113.98").tags()).containsExactly("CommandInjection", "Scanner", "InvalidFileAccess");
        assertThat(csv.get("203.0.113.98").severity()).isEqualTo(99);

        final Map<String, BitdefenderIpBlocklistDataAdapter.Entry> raw =
                BitdefenderIpBlocklistDataAdapter.parseBlocklist(new StringReader("192.0.2.7\n192.0.2.8\n"));
        assertThat(raw).containsOnlyKeys("192.0.2.7", "192.0.2.8");
        assertThat(raw.get("192.0.2.7").tags()).isEmpty();
    }

    @Test
    void downloadsListAndAnswersLookupsFromMemory() throws Exception {
        server.enqueue(new MockResponse(200, Headers.of("Content-Type", "application/json-lines"), fixture("blocklist.jsonl")));
        final BitdefenderIpBlocklistDataAdapter adapter = adapter(true);
        adapter.doStart();

        final RecordedRequest request = server.takeRequest();
        assertThat(request.getHeaders().get("auth-token")).isEqualTo(TOKEN);
        assertThat(request.getHeaders().get("Accept-Content")).isEqualTo("application/jsonl");
        assertThat(request.getUrl().queryParameter("include")).isEqualTo("all");
        assertThat(request.getUrl().queryParameter("ip_reputation_score")).isEqualTo("80");

        final LookupResult hit = adapter.doGet("192.0.2.1");
        assertThat(hit.singleValue()).isEqualTo(true);
        assertThat(hit.multiValue()).containsEntry("ip_reputation_score", 89)
                .containsEntry("tags", List.of("CommandInjection", "AccessAttempt", "Phishing"));
        assertThat(adapter.doGet("2001:db8:0::42").singleValue()).isEqualTo(true);
        assertThat(adapter.doGet("192.0.2.2").singleValue()).isEqualTo(false);
        assertThat(adapter.doGet("garbage").isEmpty()).isTrue();
    }

    @Test
    void failedRefreshKeepsPreviousList() throws Exception {
        server.enqueue(new MockResponse(200, Headers.of(), fixture("blocklist.jsonl")));
        server.enqueue(new MockResponse(500, Headers.of(), "{\"Error\": \"internal\"}"));
        final BitdefenderIpBlocklistDataAdapter adapter = adapter(true);
        adapter.doStart();

        final LookupCachePurge cachePurge = mock(LookupCachePurge.class);
        adapter.doRefresh(cachePurge);

        assertThat(adapter.size()).isEqualTo(3);
        assertThat(adapter.getError()).isPresent();
        verify(cachePurge, never()).purgeAll();
    }

    @Test
    void invalidTokenFailsStart() {
        server.enqueue(new MockResponse(401, Headers.of(), "The license expired on Mon, 30 Nov 2026 00:00:00 GMT"));
        assertThatThrownBy(() -> adapter(true).doStart())
                .hasMessageContaining("HTTP 401")
                .hasMessageContaining("The license expired on Mon, 30 Nov 2026");
    }

    @Test
    void doesNotStartWithoutToken() {
        assertThatThrownBy(() -> adapter(false).doStart()).isInstanceOf(AdapterDisabledException.class);
        assertThat(server.getRequestCount()).isZero();
    }
}
