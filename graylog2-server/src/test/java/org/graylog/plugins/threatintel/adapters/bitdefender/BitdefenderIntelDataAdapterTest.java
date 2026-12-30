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
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.NamedType;
import com.google.common.io.Resources;
import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;
import okhttp3.Headers;
import okhttp3.OkHttpClient;
import org.graylog.grn.GRNRegistry;
import org.graylog.plugins.threatintel.adapters.bitdefender.BitdefenderIntelDataAdapter.Indicator;
import org.graylog.plugins.threatintel.tools.AdapterDisabledException;
import org.graylog2.jackson.InputConfigurationBeanDeserializerModifier;
import org.graylog2.plugin.lookup.LookupDataAdapterConfiguration;
import org.graylog2.plugin.lookup.LookupResult;
import org.graylog2.security.encryption.EncryptedValue;
import org.graylog2.security.encryption.EncryptedValueService;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.graylog2.web.customization.CustomizationConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BitdefenderIntelDataAdapterTest {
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

    private BitdefenderIntelDataAdapter startedAdapter(Indicator indicator) throws Exception {
        final BitdefenderIntelDataAdapter.Config config = new BitdefenderIntelDataAdapter.Descriptor(CustomizationConfig.empty())
                .defaultConfiguration().toBuilder()
                .indicator(indicator.value())
                .apiUrl(server.url("/reputation").toString())
                .apiToken(encryptedValueService.encrypt(TOKEN))
                .build();
        final BitdefenderIntelDataAdapter adapter = new BitdefenderIntelDataAdapter("id", "bitdefender-test", config,
                new MetricRegistry(), encryptedValueService, new OkHttpClient());
        adapter.doStart();
        return adapter;
    }

    private void enqueueFixture(String fixture) throws IOException {
        enqueue(200, Resources.toString(Resources.getResource(getClass(), fixture), StandardCharsets.UTF_8));
    }

    private void enqueue(int code, String body) {
        server.enqueue(new MockResponse(code, Headers.of("Content-Type", "application/json"), body));
    }

    @Test
    void maliciousIpLookup() throws Exception {
        enqueueFixture("ip-malicious.json");
        final LookupResult result = startedAdapter(Indicator.IP).doGet("185.220.101.42");

        assertThat(result.hasError()).isFalse();
        assertThat(result.singleValue()).isEqualTo(true);
        assertThat(result.multiValue()).containsEntry("threat_indicated", true)
                .containsEntry("severity", 50)
                .containsEntry("as_owner", "Owner Example");
        // The verdict TTL recommended by Bitdefender is used for caching
        assertThat(result.cacheTTL()).isEqualTo(TimeUnit.SECONDS.toMillis(604800));

        final RecordedRequest request = server.takeRequest();
        assertThat(request.getUrl().queryParameter("ioc")).isEqualTo("185.220.101.42");
        assertThat(request.getHeaders().get("auth-token")).isEqualTo(TOKEN);
    }

    @Test
    void cleanIpLookup() throws Exception {
        enqueueFixture("ip-clean.json");
        final LookupResult result = startedAdapter(Indicator.IP).doGet("8.8.8.8");

        assertThat(result.singleValue()).isEqualTo(false);
        assertThat(result.multiValue()).containsEntry("threat_indicated", false);
        assertThat(result.hasTTL()).isFalse();
    }

    @Test
    void privateAndInvalidIpsAreNotSentToBitdefender() throws Exception {
        final BitdefenderIntelDataAdapter adapter = startedAdapter(Indicator.IP);

        assertThat(adapter.doGet("10.1.2.3").isEmpty()).isTrue();
        assertThat(adapter.doGet("192.168.0.1").isEmpty()).isTrue();
        assertThat(adapter.doGet("127.0.0.1").isEmpty()).isTrue();
        assertThat(adapter.doGet("fd00::1").isEmpty()).isTrue();
        assertThat(adapter.doGet("not-an-ip").isEmpty()).isTrue();
        assertThat(server.getRequestCount()).isZero();
    }

    @Test
    void urlLookupWithNormalizedResponseKey() throws Exception {
        enqueueFixture("url-malicious.json");
        final LookupResult result = startedAdapter(Indicator.URL).doGet("https://mysample.com/0.8844859802393459");

        assertThat(result.singleValue()).isEqualTo(true);
        assertThat(result.multiValue()).containsKey("categories");
        assertThat(result.cacheTTL()).isEqualTo(BitdefenderIntelDataAdapter.WEB_VERDICT_TTL_MILLIS);
    }

    @Test
    void fileHashLookup() throws Exception {
        enqueueFixture("file-malicious.json");
        final LookupResult result = startedAdapter(Indicator.FILE)
                .doGet("65105E19FED1126655B6C51FC6DBD4939C7FC397CE966C4792A0FB283B2D8280");

        assertThat(result.singleValue()).isEqualTo(true);
        assertThat(result.multiValue()).containsEntry("threat_family", "expiro");
        assertThat(server.takeRequest().getUrl().queryParameter("ioc"))
                .isEqualTo("65105e19fed1126655b6c51fc6dbd4939c7fc397ce966c4792a0fb283b2d8280");
    }

    @Test
    void cveLookupUsesCveParameterAndReturnsHighestCvssScore() throws Exception {
        enqueueFixture("cve.json");
        final LookupResult result = startedAdapter(Indicator.CVE).doGet("cve-2017-11882");

        assertThat(result.singleValue()).isEqualTo(9.3);
        assertThat(result.multiValue()).containsEntry("cisa_known_exploited", true);
        assertThat(server.takeRequest().getUrl().queryParameter("cve")).isEqualTo("CVE-2017-11882");
    }

    @Test
    void notFoundReturnsEmptyResult() throws Exception {
        enqueue(404, "{\"error\": \"cve_id not found\"}");
        assertThat(startedAdapter(Indicator.CVE).doGet("CVE-2099-0001").isEmpty()).isTrue();
    }

    @Test
    void invalidTokenReturnsError() throws Exception {
        enqueue(401, "The license expired on Mon, 30 Nov 2026 00:00:00 GMT\n");
        final LookupResult result = startedAdapter(Indicator.DOMAIN).doGet("example.com");

        assertThat(result.hasError()).isTrue();
        assertThat(String.valueOf(result.singleValue()))
                .contains("HTTP 401")
                .endsWith(": The license expired on Mon, 30 Nov 2026 00:00:00 GMT");
    }

    @Test
    void doesNotStartWithoutToken() {
        final BitdefenderIntelDataAdapter.Config config = new BitdefenderIntelDataAdapter.Descriptor(CustomizationConfig.empty())
                .defaultConfiguration();
        final BitdefenderIntelDataAdapter adapter = new BitdefenderIntelDataAdapter("id", "bitdefender-test", config,
                new MetricRegistry(), encryptedValueService, new OkHttpClient());

        assertThatThrownBy(adapter::doStart).isInstanceOf(AdapterDisabledException.class);
        assertThat(adapter.doGet("8.8.8.8").hasError()).isTrue();
    }

    @Test
    void normalizeKey() {
        assertThat(BitdefenderIntelDataAdapter.normalizeKey(Indicator.IP, " 2001:4860:4860:0:0:0:0:8888 "))
                .contains("2001:4860:4860::8888");
        assertThat(BitdefenderIntelDataAdapter.normalizeKey(Indicator.IP, "100.64.1.1")).isEmpty();
        assertThat(BitdefenderIntelDataAdapter.normalizeKey(Indicator.DOMAIN, "Example.COM")).contains("example.com");
        assertThat(BitdefenderIntelDataAdapter.normalizeKey(Indicator.FILE, "abc")).isEmpty();
        assertThat(BitdefenderIntelDataAdapter.normalizeKey(Indicator.FILE, "D41D8CD98F00B204E9800998ECF8427E"))
                .contains("d41d8cd98f00b204e9800998ecf8427e");
        assertThat(BitdefenderIntelDataAdapter.normalizeKey(Indicator.CVE, "CVE-17-1")).isEmpty();
        assertThat(BitdefenderIntelDataAdapter.normalizeKey(Indicator.URL, "  ")).isEqualTo(Optional.empty());
    }

    @Test
    void contentPackStyleConfigEncryptsPlainTokenAndAppliesDefaults() throws Exception {
        final ObjectMapper objectMapper = new ObjectMapperProvider(getClass().getClassLoader(),
                Set.of(new NamedType(BitdefenderIntelDataAdapter.Config.class, BitdefenderIntelDataAdapter.NAME)),
                encryptedValueService, GRNRegistry.createWithBuiltinTypes(),
                InputConfigurationBeanDeserializerModifier.withoutConfig()).get();

        final LookupDataAdapterConfiguration parsed = objectMapper.convertValue(Map.of(
                "type", BitdefenderIntelDataAdapter.NAME,
                "indicator", "domain",
                "api_token", TOKEN), LookupDataAdapterConfiguration.class);

        assertThat(parsed).isInstanceOf(BitdefenderIntelDataAdapter.Config.class);
        final BitdefenderIntelDataAdapter.Config config = (BitdefenderIntelDataAdapter.Config) parsed;
        assertThat(config.apiToken().isSet()).isTrue();
        assertThat(encryptedValueService.decrypt(config.apiToken())).isEqualTo(TOKEN);
        assertThat(config.apiUrl()).isEqualTo(BitdefenderIntelDataAdapter.DEFAULT_API_URL);
        assertThat(config.validate()).isEmpty();
    }

    @Test
    void prepareConfigUpdateKeepsOrDeletesToken() {
        final EncryptedValue existingToken = encryptedValueService.encrypt(TOKEN);
        final BitdefenderIntelDataAdapter.Config existing = BitdefenderIntelDataAdapter.Config.Builder.create()
                .type(BitdefenderIntelDataAdapter.NAME).indicator("ip").apiToken(existingToken).build();

        final BitdefenderIntelDataAdapter.Config kept = (BitdefenderIntelDataAdapter.Config) existing.prepareConfigUpdate(
                existing.toBuilder().apiToken(EncryptedValue.createWithKeepValue()).build());
        assertThat(kept.apiToken()).isEqualTo(existingToken);

        final BitdefenderIntelDataAdapter.Config deleted = (BitdefenderIntelDataAdapter.Config) existing.prepareConfigUpdate(
                existing.toBuilder().apiToken(EncryptedValue.createWithDeleteValue()).build());
        assertThat(deleted.apiToken().isSet()).isFalse();
    }
}
