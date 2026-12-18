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
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonTypeName;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.google.auto.value.AutoValue;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.Interner;
import com.google.common.collect.Interners;
import com.google.common.collect.Multimap;
import com.google.inject.assistedinject.Assisted;
import jakarta.annotation.Nonnull;
import jakarta.inject.Inject;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.graylog.plugins.threatintel.tools.AdapterDisabledException;
import org.graylog2.plugin.lookup.LookupCachePurge;
import org.graylog2.plugin.lookup.LookupDataAdapter;
import org.graylog2.plugin.lookup.LookupDataAdapterConfiguration;
import org.graylog2.plugin.lookup.LookupResult;
import org.graylog2.security.encryption.EncryptedValue;
import org.graylog2.security.encryption.EncryptedValueService;
import org.graylog2.web.customization.CustomizationConfig;
import org.joda.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.annotation.Nullable;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static com.google.common.base.Strings.isNullOrEmpty;
import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Lookup data adapter for the Bitdefender IP Blocklist: a periodically downloaded list of IP addresses associated
 * with high-risk malicious activity. Lookups are answered from memory, so they are cheap and can be used for every
 * message (e.g. in the global {@code threat_intel_lookup_ip} pipeline function).
 * <p>
 * The single value of a lookup result is {@code true} if the IP address is on the blocklist, {@code false}
 * otherwise. Matches also carry the tags and scores Bitdefender provides for the address.
 */
public class BitdefenderIpBlocklistDataAdapter extends LookupDataAdapter {
    public static final String NAME = "bitdefender-ip-blocklist";

    static final String DEFAULT_API_URL = "https://reputation.ti.bitdefender.com/network/blocklist";
    static final int DEFAULT_MIN_REPUTATION_SCORE = 70;
    static final long DEFAULT_REFRESH_INTERVAL_SECONDS = TimeUnit.HOURS.toSeconds(1);
    static final long MIN_REFRESH_INTERVAL_SECONDS = TimeUnit.MINUTES.toSeconds(10);

    private static final Logger LOG = LoggerFactory.getLogger(BitdefenderIpBlocklistDataAdapter.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    // Tag combinations repeat a lot across entries, share the list instances to keep the memory footprint down
    private static final Interner<List<String>> TAG_INTERNER = Interners.newWeakInterner();

    private final Config config;
    private final EncryptedValueService encryptedValueService;
    private final OkHttpClient httpClient;
    private final AtomicReference<Map<String, Entry>> blocklist = new AtomicReference<>(Collections.emptyMap());

    @Inject
    public BitdefenderIpBlocklistDataAdapter(@Assisted("id") String id,
                                             @Assisted("name") String name,
                                             @Assisted LookupDataAdapterConfiguration config,
                                             MetricRegistry metricRegistry,
                                             EncryptedValueService encryptedValueService,
                                             OkHttpClient httpClient) {
        super(id, name, config, metricRegistry);
        this.config = (Config) config;
        this.encryptedValueService = encryptedValueService;
        this.httpClient = httpClient.newBuilder()
                .connectTimeout(this.config.httpConnectTimeout(), TimeUnit.MILLISECONDS)
                .readTimeout(this.config.httpReadTimeout(), TimeUnit.MILLISECONDS)
                .build();
    }

    @Override
    protected void doStart() throws Exception {
        if (HttpUrl.parse(config.apiUrl()) == null) {
            throw new IllegalArgumentException(f("Bitdefender IP blocklist URL is invalid: <%s>", config.apiUrl()));
        }
        final String token = apiToken().orElseThrow(() -> new AdapterDisabledException(
                "No Bitdefender API token configured. Edit the data adapter and add the access token for the Bitdefender IP Blocklist."));
        final Map<String, Entry> entries = fetchBlocklist(token);
        blocklist.set(entries);
        LOG.info("Loaded {} entries from the Bitdefender IP blocklist.", entries.size());
    }

    @Override
    protected void doStop() throws Exception {
        blocklist.set(Collections.emptyMap());
    }

    @Override
    public Duration refreshInterval() {
        return Duration.standardSeconds(Math.max(config.refreshInterval(), MIN_REFRESH_INTERVAL_SECONDS));
    }

    @Override
    protected void doRefresh(LookupCachePurge cachePurge) throws Exception {
        final Optional<String> token = apiToken();
        if (token.isEmpty()) {
            return;
        }
        try {
            final Map<String, Entry> entries = fetchBlocklist(token.get());
            blocklist.set(entries);
            clearError();
            cachePurge.purgeAll();
            LOG.debug("Refreshed Bitdefender IP blocklist, {} entries.", entries.size());
        } catch (Exception e) {
            // Keep serving the previous list, but surface the problem on the data adapter
            LOG.warn("Couldn't refresh Bitdefender IP blocklist, keeping the previous {} entries: {}",
                    blocklist.get().size(), e.getMessage());
            setError(e);
        }
    }

    private Optional<String> apiToken() {
        final String token = config.apiToken() == null ? null : encryptedValueService.decrypt(config.apiToken());
        return isNullOrEmpty(token) ? Optional.empty() : Optional.of(token);
    }

    private Map<String, Entry> fetchBlocklist(String token) throws IOException {
        final HttpUrl url = HttpUrl.get(config.apiUrl()).newBuilder()
                .setQueryParameter("include", "all")
                .setQueryParameter("ip_reputation_score", String.valueOf(config.minReputationScore()))
                .build();
        final Request request = new Request.Builder()
                .get()
                .url(url)
                .header(BitdefenderIntelDataAdapter.AUTH_HEADER, token)
                // Bitdefender uses a custom header to select the response format
                .header("Accept-Content", "application/jsonl")
                .header("Accept", "application/jsonl, application/json-lines, text/csv;q=0.5")
                .header("User-Agent", config.httpUserAgent())
                .build();

        try (final Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException(f("Bitdefender IP blocklist download failed: %s",
                        BitdefenderIntelDataAdapter.describeHttpError(response)));
            }
            final ResponseBody body = response.body();
            if (body == null) {
                throw new IOException("Bitdefender IP blocklist download returned an empty body");
            }
            // OkHttp transparently handles the gzip content encoding
            return parseBlocklist(body.charStream());
        }
    }

    /**
     * Parses the blocklist. Supports the JSON lines, CSV and raw (one IP per line) formats.
     */
    @VisibleForTesting
    static Map<String, Entry> parseBlocklist(Reader reader) throws IOException {
        final Map<String, Entry> entries = new HashMap<>();
        int skipped = 0;
        try (final BufferedReader lines = new BufferedReader(reader)) {
            String line;
            while ((line = lines.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#") || line.startsWith("ip,")) {
                    continue;
                }
                final Optional<Entry> entry = line.startsWith("{") ? parseJsonLine(line) : parseCsvLine(line);
                if (entry.isPresent()) {
                    entries.put(entry.get().ip(), entry.get());
                } else {
                    skipped++;
                }
            }
        }
        if (skipped > 0) {
            LOG.debug("Skipped {} unparseable lines in the Bitdefender IP blocklist.", skipped);
        }
        return Collections.unmodifiableMap(entries);
    }

    private static Optional<Entry> parseJsonLine(String line) {
        try {
            final JsonNode node = OBJECT_MAPPER.readTree(line);
            final String ip = IpAddresses.canonicalize(node.path("ip").asText(null));
            if (ip == null) {
                return Optional.empty();
            }
            final List<String> tags = new ArrayList<>();
            node.path("tags").forEach(tag -> tags.add(tag.asText()));
            return Optional.of(new Entry(ip, internTags(tags),
                    intOrNull(node, "confidence"), intOrNull(node, "severity"), intOrNull(node, "ip_reputation_score")));
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    /**
     * CSV format: <code>ip,tags,confidence,severity,ip_reputation_score</code> where tags is a quoted list such as
     * <code>"['Scanner', 'CommandInjection']"</code>. A line with a bare IP address (raw format) is also accepted.
     */
    private static Optional<Entry> parseCsvLine(String line) {
        final List<String> columns = splitCsv(line);
        final String ip = IpAddresses.canonicalize(columns.get(0).trim());
        if (ip == null) {
            return Optional.empty();
        }
        final List<String> tags = new ArrayList<>();
        if (columns.size() > 1) {
            for (String tag : columns.get(1).replaceAll("[\\[\\]'\"]", "").split(",")) {
                if (!tag.isBlank()) {
                    tags.add(tag.trim());
                }
            }
        }
        return Optional.of(new Entry(ip, internTags(tags),
                intColumn(columns, 2), intColumn(columns, 3), intColumn(columns, 4)));
    }

    private static List<String> splitCsv(String line) {
        final List<String> columns = new ArrayList<>();
        final StringBuilder current = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            final char c = line.charAt(i);
            if (c == '"') {
                quoted = !quoted;
            } else if (c == ',' && !quoted) {
                columns.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        columns.add(current.toString());
        return columns;
    }

    private static List<String> internTags(List<String> tags) {
        return TAG_INTERNER.intern(ImmutableList.copyOf(tags));
    }

    @Nullable
    private static Integer intOrNull(JsonNode node, String field) {
        final JsonNode value = node.path(field);
        return value.canConvertToInt() ? value.asInt() : null;
    }

    @Nullable
    private static Integer intColumn(List<String> columns, int index) {
        if (columns.size() <= index) {
            return null;
        }
        try {
            return Integer.valueOf(columns.get(index).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    protected LookupResult doGet(Object key) {
        final String ip = IpAddresses.canonicalize(String.valueOf(key).trim());
        if (ip == null) {
            return LookupResult.empty();
        }
        final Map<String, Entry> entries = blocklist.get();
        if (entries.isEmpty()) {
            // The list has not been loaded (yet), we cannot tell whether the address is listed
            return LookupResult.empty();
        }
        final Entry entry = entries.get(ip);
        if (entry == null) {
            return LookupResult.single(false);
        }
        return LookupResult.multi(true, entry.toMap());
    }

    @VisibleForTesting
    int size() {
        return blocklist.get().size();
    }

    @Override
    public void set(Object key, Object value) {
        // Not supported
    }

    public record Entry(String ip, List<String> tags, @Nullable Integer confidence, @Nullable Integer severity,
                        @Nullable Integer ipReputationScore) {
        Map<Object, Object> toMap() {
            final Map<Object, Object> map = new LinkedHashMap<>();
            map.put("ip", ip);
            map.put("tags", tags);
            if (confidence != null) {
                map.put("confidence", confidence);
            }
            if (severity != null) {
                map.put("severity", severity);
            }
            if (ipReputationScore != null) {
                map.put("ip_reputation_score", ipReputationScore);
            }
            return map;
        }
    }

    public interface Factory extends LookupDataAdapter.Factory<BitdefenderIpBlocklistDataAdapter> {
        @Override
        BitdefenderIpBlocklistDataAdapter create(@Assisted("id") String id,
                                                 @Assisted("name") String name,
                                                 LookupDataAdapterConfiguration configuration);

        @Override
        Descriptor getDescriptor();
    }

    public static class Descriptor extends LookupDataAdapter.Descriptor<Config> {
        private final CustomizationConfig customizationConfig;

        @Inject
        public Descriptor(CustomizationConfig customizationConfig) {
            super(NAME, Config.class);
            this.customizationConfig = customizationConfig;
        }

        @Override
        public Config defaultConfiguration() {
            return Config.Builder.create()
                    .type(NAME)
                    .httpUserAgent("%1$s Threat Intelligence".formatted(customizationConfig.productName()))
                    .build();
        }
    }

    @AutoValue
    @JsonAutoDetect
    @JsonDeserialize(builder = Config.Builder.class)
    @JsonTypeName(NAME)
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    public abstract static class Config implements LookupDataAdapterConfiguration {
        @Override
        @JsonProperty(TYPE_FIELD)
        public abstract String type();

        @JsonProperty("api_token")
        public abstract EncryptedValue apiToken();

        @JsonProperty("api_url")
        @NotEmpty
        public abstract String apiUrl();

        @JsonProperty("min_reputation_score")
        @Min(1)
        @Max(99)
        public abstract int minReputationScore();

        @JsonProperty("refresh_interval")
        @Min(600)
        public abstract long refreshInterval();

        @JsonProperty("http_user_agent")
        @NotEmpty
        public abstract String httpUserAgent();

        @JsonProperty("http_connect_timeout")
        @Min(1)
        public abstract long httpConnectTimeout();

        @JsonProperty("http_read_timeout")
        @Min(1)
        public abstract long httpReadTimeout();

        public static Builder builder() {
            return new AutoValue_BitdefenderIpBlocklistDataAdapter_Config.Builder();
        }

        public abstract Builder toBuilder();

        @Override
        public Optional<Multimap<String, String>> validate() {
            final ArrayListMultimap<String, String> errors = ArrayListMultimap.create();
            if (HttpUrl.parse(apiUrl()) == null) {
                errors.put("api_url", "Invalid URL");
            }
            if (minReputationScore() < 1 || minReputationScore() > 99) {
                errors.put("min_reputation_score", "Value must be between 1 and 99");
            }
            if (refreshInterval() < MIN_REFRESH_INTERVAL_SECONDS) {
                errors.put("refresh_interval", f("Value cannot be smaller than %d seconds", MIN_REFRESH_INTERVAL_SECONDS));
            }
            if (httpConnectTimeout() < 1) {
                errors.put("http_connect_timeout", "Value cannot be smaller than 1");
            }
            if (httpReadTimeout() < 1) {
                errors.put("http_read_timeout", "Value cannot be smaller than 1");
            }
            return errors.isEmpty() ? Optional.empty() : Optional.of(errors);
        }

        @Override
        @JsonIgnore
        public LookupDataAdapterConfiguration prepareConfigUpdate(@Nonnull LookupDataAdapterConfiguration newConfig) {
            final Config newBlocklistConfig = (Config) newConfig;
            return newBlocklistConfig.toBuilder()
                    .apiToken(EncryptedValues.merge(apiToken(), newBlocklistConfig.apiToken()))
                    .build();
        }

        @AutoValue.Builder
        public abstract static class Builder {
            @JsonCreator
            public static Builder create() {
                return Config.builder()
                        .apiToken(EncryptedValue.createUnset())
                        .apiUrl(DEFAULT_API_URL)
                        .minReputationScore(DEFAULT_MIN_REPUTATION_SCORE)
                        .refreshInterval(DEFAULT_REFRESH_INTERVAL_SECONDS)
                        .httpUserAgent("Graylog Threat Intelligence")
                        .httpConnectTimeout(10000)
                        .httpReadTimeout(300000);
            }

            @JsonProperty(TYPE_FIELD)
            public abstract Builder type(String type);

            @JsonProperty("api_token")
            public abstract Builder apiToken(EncryptedValue apiToken);

            @JsonProperty("api_url")
            public abstract Builder apiUrl(String apiUrl);

            @JsonProperty("min_reputation_score")
            public abstract Builder minReputationScore(int minReputationScore);

            @JsonProperty("refresh_interval")
            public abstract Builder refreshInterval(long refreshInterval);

            @JsonProperty("http_user_agent")
            public abstract Builder httpUserAgent(String httpUserAgent);

            @JsonProperty("http_connect_timeout")
            public abstract Builder httpConnectTimeout(long httpConnectTimeout);

            @JsonProperty("http_read_timeout")
            public abstract Builder httpReadTimeout(long httpReadTimeout);

            public abstract Config build();
        }
    }
}
