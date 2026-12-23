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

import com.codahale.metrics.Meter;
import com.codahale.metrics.MetricRegistry;
import com.codahale.metrics.Timer;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonTypeName;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.google.auto.value.AutoValue;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.Multimap;
import com.google.inject.assistedinject.Assisted;
import jakarta.annotation.Nonnull;
import jakarta.inject.Inject;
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

import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.google.common.base.Strings.isNullOrEmpty;
import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Lookup data adapter for the <a href="https://www.bitdefender.com/en-us/business/products/threat-intelligence">Bitdefender
 * Intelligence API</a>. Each lookup results in one API request (the lookup table cache should be used to limit the
 * number of requests).
 * <p>
 * One adapter instance handles one indicator type (IP address, domain, URL, file hash or CVE), so that keys can be
 * validated before an API request is made, private addresses are never sent to Bitdefender and the lookup table
 * cache is not shared between unrelated indicator types.
 * <p>
 * The single value of the lookup result is a boolean that indicates whether Bitdefender knows the indicator to be
 * malicious (for CVEs it is the highest available CVSS score). The multi value contains the full Bitdefender record
 * plus a {@value #THREAT_INDICATED} boolean.
 */
public class BitdefenderIntelDataAdapter extends LookupDataAdapter {
    public static final String NAME = "bitdefender-intel";
    public static final String THREAT_INDICATED = "threat_indicated";

    static final String DEFAULT_API_URL = "https://reputation.ti.bitdefender.com/reputation";
    static final String AUTH_HEADER = "auth-token";

    // Bitdefender recommends caching URL/domain verdicts for no more than 30 minutes.
    static final long WEB_VERDICT_TTL_MILLIS = TimeUnit.MINUTES.toMillis(30);

    private static final Logger LOG = LoggerFactory.getLogger(BitdefenderIntelDataAdapter.class);
    // Don't use the object mapper from ObjectMapperProvider to make sure we are not affected by changes in that one
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final TypeReference<Map<Object, Object>> MAP_TYPE_REFERENCE = new TypeReference<>() {};
    private static final Pattern FILE_HASH_PATTERN = Pattern.compile("^(?:[a-f0-9]{32}|[a-f0-9]{40}|[a-f0-9]{64})$");
    private static final Pattern CVE_PATTERN = Pattern.compile("^CVE-\\d{4}-\\d{4,}$");
    private static final int MAX_KEY_LENGTH = 4096;
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final long MAX_ERROR_BODY_BYTES = 1024;
    private static final int MAX_ERROR_REASON_LENGTH = 200;

    public enum Indicator {
        IP("ip"),
        DOMAIN("domain"),
        URL("url"),
        FILE("file"),
        CVE("cve");

        private final String value;

        Indicator(String value) {
            this.value = value;
        }

        public String value() {
            return value;
        }

        public static Optional<Indicator> fromValue(String value) {
            return Arrays.stream(values()).filter(i -> i.value.equals(value)).findFirst();
        }

        static String allowedValues() {
            return Arrays.stream(values()).map(Indicator::value).collect(Collectors.joining(", "));
        }
    }

    private final Config config;
    private final EncryptedValueService encryptedValueService;
    private final OkHttpClient httpClient;
    private final Timer httpRequestTimer;
    private final Meter httpRequestErrors;

    private volatile Indicator indicator;
    private volatile HttpUrl parsedApiUrl;
    private volatile String apiToken;

    @Inject
    public BitdefenderIntelDataAdapter(@Assisted("id") String id,
                                       @Assisted("name") String name,
                                       @Assisted LookupDataAdapterConfiguration config,
                                       MetricRegistry metricRegistry,
                                       EncryptedValueService encryptedValueService,
                                       OkHttpClient httpClient) {
        super(id, name, config, metricRegistry);
        this.config = (Config) config;
        this.encryptedValueService = encryptedValueService;
        this.httpClient = httpClient.newBuilder() // Copy HTTP client to be able to modify it
                .connectTimeout(this.config.httpConnectTimeout(), TimeUnit.MILLISECONDS)
                .readTimeout(this.config.httpReadTimeout(), TimeUnit.MILLISECONDS)
                .build();
        this.httpRequestTimer = metricRegistry.timer(MetricRegistry.name(getClass(), "httpRequestTime"));
        this.httpRequestErrors = metricRegistry.meter(MetricRegistry.name(getClass(), "httpRequestErrors"));
    }

    @Override
    protected void doStart() throws Exception {
        this.indicator = Indicator.fromValue(config.indicator())
                .orElseThrow(() -> new IllegalArgumentException(f("Invalid Bitdefender indicator <%s> - allowed: %s",
                        config.indicator(), Indicator.allowedValues())));

        final HttpUrl url = isNullOrEmpty(config.apiUrl()) ? null : HttpUrl.parse(config.apiUrl());
        if (url == null) {
            throw new IllegalArgumentException(f("Bitdefender API URL is missing or invalid: <%s>", config.apiUrl()));
        }
        this.parsedApiUrl = url;

        final String token = config.apiToken() == null ? null : encryptedValueService.decrypt(config.apiToken());
        if (isNullOrEmpty(token)) {
            throw new AdapterDisabledException("No Bitdefender API token configured. Edit the data adapter and add the "
                    + "access token for the Bitdefender Intelligence API.");
        }
        this.apiToken = token;
    }

    @Override
    protected void doStop() throws Exception {
        this.apiToken = null;
    }

    @Override
    public Duration refreshInterval() {
        return Duration.ZERO;
    }

    @Override
    protected void doRefresh(LookupCachePurge cachePurge) throws Exception {
        // Not needed, every lookup is a live API request
    }

    @Override
    protected LookupResult doGet(Object keyObject) {
        final String token = this.apiToken;
        if (token == null) {
            return LookupResult.withError("Bitdefender data adapter is not running. Check the API token.");
        }

        final Optional<String> normalizedKey = normalizeKey(indicator, String.valueOf(keyObject));
        if (normalizedKey.isEmpty()) {
            return LookupResult.empty();
        }
        final String key = normalizedKey.get();

        final HttpUrl url = parsedApiUrl.newBuilder()
                .addQueryParameter(indicator == Indicator.CVE ? "cve" : "ioc", key)
                .build();
        final Request request = new Request.Builder()
                .get()
                .url(url)
                .header(AUTH_HEADER, token)
                .header("Accept", "application/json")
                .header("User-Agent", config.httpUserAgent())
                .build();

        final Timer.Context time = httpRequestTimer.time();
        try (final Response response = httpClient.newCall(request).execute()) {
            if (response.isSuccessful()) {
                final ResponseBody body = response.body();
                return parseResponse(indicator, key, body == null ? null : body.string());
            }
            if (response.code() == 404) {
                // Returned for unknown CVE, actor and malware family IDs
                return LookupResult.empty();
            }

            httpRequestErrors.mark();
            final String error = describeHttpError(response);
            LOG.warn("Bitdefender {} lookup for key <{}> failed: {}", indicator.value(), key, error);
            return LookupResult.withError(f("Bitdefender %s lookup for <%s> failed: %s", indicator.value(), key, error));
        } catch (IOException e) {
            httpRequestErrors.mark();
            LOG.error("Bitdefender {} lookup for key <{}> failed", indicator.value(), key, e);
            return LookupResult.withError(f("Bitdefender %s lookup for <%s> failed: %s", indicator.value(), key, e.getMessage()));
        } finally {
            time.stop();
        }
    }

    static String describeHttpError(Response response) {
        final String description = describeHttpError(response.code());
        try {
            // Bitdefender returns the precise reason as a short plain-text body, e.g. "The license expired on ..."
            final String reason = WHITESPACE.matcher(response.peekBody(MAX_ERROR_BODY_BYTES).string()).replaceAll(" ").strip();
            if (reason.isEmpty()) {
                return description;
            }
            return f("%s: %s", description, reason.length() > MAX_ERROR_REASON_LENGTH
                    ? reason.substring(0, MAX_ERROR_REASON_LENGTH) + "..."
                    : reason);
        } catch (IOException e) {
            return description;
        }
    }

    @VisibleForTesting
    static String describeHttpError(int code) {
        return switch (code) {
            case 401 -> "HTTP 401 - the API token is invalid, expired, revoked or missing access rights";
            case 403 -> "HTTP 403 - the API token does not grant access to the Bitdefender Intelligence API";
            case 429 -> "HTTP 429 - the Bitdefender API rate limit has been exceeded";
            default -> f("HTTP %d", code);
        };
    }

    /**
     * Validates and normalizes a lookup key for the given indicator type. Returns an empty optional for keys that
     * must not be sent to Bitdefender (invalid values, private or reserved IP addresses).
     */
    @VisibleForTesting
    static Optional<String> normalizeKey(Indicator indicator, String rawKey) {
        if (rawKey == null) {
            return Optional.empty();
        }
        final String key = rawKey.trim();
        if (key.isEmpty() || key.length() > MAX_KEY_LENGTH) {
            return Optional.empty();
        }

        switch (indicator) {
            case IP:
                if (!IpAddresses.isValid(key)) {
                    LOG.debug("<{}> is not a valid IP address, skipping Bitdefender lookup.", key);
                    return Optional.empty();
                }
                if (!IpAddresses.isPublic(key)) {
                    LOG.debug("<{}> is a private or reserved IP address, skipping Bitdefender lookup.", key);
                    return Optional.empty();
                }
                return Optional.of(IpAddresses.canonicalize(key));
            case FILE:
                final String hash = key.toLowerCase(Locale.ROOT);
                return FILE_HASH_PATTERN.matcher(hash).matches() ? Optional.of(hash) : Optional.empty();
            case CVE:
                final String cve = key.toUpperCase(Locale.ROOT);
                return CVE_PATTERN.matcher(cve).matches() ? Optional.of(cve) : Optional.empty();
            case DOMAIN:
                // Domains are case-insensitive, normalizing improves the cache hit rate
                final String domain = key.toLowerCase(Locale.ROOT);
                return domain.contains(" ") ? Optional.empty() : Optional.of(domain);
            case URL:
            default:
                return key.contains(" ") ? Optional.empty() : Optional.of(key);
        }
    }

    @VisibleForTesting
    LookupResult parseResponse(Indicator indicator, String key, String body) {
        if (isNullOrEmpty(body)) {
            return LookupResult.empty();
        }
        try {
            final JsonNode root = OBJECT_MAPPER.readTree(body);
            if (root == null || !root.isObject()) {
                return LookupResult.empty();
            }
            return indicator == Indicator.CVE ? parseCveResponse(root) : parseIocResponse(indicator, key, root);
        } catch (IOException e) {
            LOG.warn("Couldn't parse Bitdefender response for key <{}> as JSON", key, e);
            return LookupResult.withError(f("Couldn't parse Bitdefender response for <%s>", key));
        }
    }

    private LookupResult parseIocResponse(Indicator indicator, String key, JsonNode root) {
        final JsonNode record = unwrapIocRecord(root, key);
        if (record == null || !record.isObject()) {
            return LookupResult.empty();
        }

        final boolean malicious;
        if (indicator == Indicator.FILE) {
            malicious = "malicious".equalsIgnoreCase(record.path("status").asText(""));
        } else {
            malicious = record.path("status_code").asInt(0) == 1;
        }

        final Map<Object, Object> values = new LinkedHashMap<>(OBJECT_MAPPER.convertValue(record, MAP_TYPE_REFERENCE));
        values.put(THREAT_INDICATED, malicious);

        final LookupResult.Builder builder = LookupResult.withoutTTL().single(malicious).multiValue(values);
        if (indicator == Indicator.DOMAIN || indicator == Indicator.URL) {
            builder.cacheTTL(WEB_VERDICT_TTL_MILLIS);
        } else if (indicator == Indicator.IP && malicious && record.path("TTL").asLong(0) > 0) {
            // Bitdefender's recommended validity of the verdict
            builder.cacheTTL(TimeUnit.SECONDS.toMillis(record.path("TTL").asLong()));
        }
        return builder.build();
    }

    /**
     * IoC responses are wrapped in an object whose only key is the indicator, e.g. <code>{"1.2.3.4": {...}}</code>.
     * Bitdefender may normalize the key (for example by stripping the URL scheme), so fall back to the single entry.
     */
    private static JsonNode unwrapIocRecord(JsonNode root, String key) {
        if (root.has("status_code") || root.has("status") || root.has("ioc_type")) {
            return root;
        }
        if (root.has(key)) {
            return root.get(key);
        }
        if (root.size() == 1) {
            return root.elements().next();
        }
        return null;
    }

    private LookupResult parseCveResponse(JsonNode root) {
        if (!root.hasNonNull("cve")) {
            return LookupResult.empty();
        }
        final Map<Object, Object> values = new LinkedHashMap<>(OBJECT_MAPPER.convertValue(root, MAP_TYPE_REFERENCE));
        final JsonNode cvss = root.path("CVSS_score");
        final double score = Math.max(cvss.path("v3").asDouble(0), cvss.path("v2").asDouble(0));
        return LookupResult.withoutTTL().single(score).multiValue(values).build();
    }

    @Override
    public void set(Object key, Object value) {
        // Not supported
    }

    public interface Factory extends LookupDataAdapter.Factory<BitdefenderIntelDataAdapter> {
        @Override
        BitdefenderIntelDataAdapter create(@Assisted("id") String id,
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
            return Config.builder()
                    .type(NAME)
                    .indicator(Indicator.IP.value())
                    .apiToken(EncryptedValue.createUnset())
                    .apiUrl(DEFAULT_API_URL)
                    .httpUserAgent("%1$s Threat Intelligence".formatted(customizationConfig.productName()))
                    .httpConnectTimeout(10000)
                    .httpReadTimeout(30000)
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

        @JsonProperty("indicator")
        @NotEmpty
        public abstract String indicator();

        @JsonProperty("api_token")
        public abstract EncryptedValue apiToken();

        @JsonProperty("api_url")
        @NotEmpty
        public abstract String apiUrl();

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
            return new AutoValue_BitdefenderIntelDataAdapter_Config.Builder();
        }

        public abstract Builder toBuilder();

        @Override
        public Optional<Multimap<String, String>> validate() {
            final ArrayListMultimap<String, String> errors = ArrayListMultimap.create();

            if (Indicator.fromValue(indicator()).isEmpty()) {
                errors.put("indicator", f("Invalid value - allowed: %s", Indicator.allowedValues()));
            }
            if (HttpUrl.parse(apiUrl()) == null) {
                errors.put("api_url", "Invalid URL");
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
            final Config newBitdefenderConfig = (Config) newConfig;
            return newBitdefenderConfig.toBuilder()
                    .apiToken(EncryptedValues.merge(apiToken(), newBitdefenderConfig.apiToken()))
                    .build();
        }

        @AutoValue.Builder
        public abstract static class Builder {
            @JsonCreator
            public static Builder create() {
                return Config.builder()
                        .apiToken(EncryptedValue.createUnset())
                        .apiUrl(DEFAULT_API_URL)
                        .httpUserAgent("Graylog Threat Intelligence")
                        .httpConnectTimeout(10000)
                        .httpReadTimeout(30000);
            }

            @JsonProperty(TYPE_FIELD)
            public abstract Builder type(String type);

            @JsonProperty("indicator")
            public abstract Builder indicator(String indicator);

            @JsonProperty("api_token")
            public abstract Builder apiToken(EncryptedValue apiToken);

            @JsonProperty("api_url")
            public abstract Builder apiUrl(String apiUrl);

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
