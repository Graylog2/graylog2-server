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
package org.graylog.plugins.threatintel.functions.bitdefender;

import com.google.common.collect.ImmutableMap;
import org.graylog.plugins.threatintel.adapters.bitdefender.BitdefenderIntelDataAdapter;
import org.graylog.plugins.threatintel.adapters.bitdefender.BitdefenderIntelDataAdapter.Indicator;

import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import static org.graylog.plugins.threatintel.functions.bitdefender.BitdefenderLookupResult.THREAT_INDICATED;

/**
 * Maps a Bitdefender Intelligence API record (the multi value of a lookup result) to flat message fields.
 * Lists are joined with ", " and Unix timestamps are converted to ISO-8601 strings so the fields are easy to search.
 */
final class BitdefenderFieldMapper {
    static final String PREFIX = "bitdefender_";

    private record Mapping(String source, String target) {}

    private static final List<Mapping> IP_FIELDS = List.of(
            new Mapping("severity", "severity"),
            new Mapping("confidence", "confidence"),
            new Mapping("popularity", "popularity"),
            new Mapping("tags", "tags"),
            new Mapping("flags", "flags"),
            new Mapping("first_seen", "first_seen"),
            new Mapping("timestamp", "last_seen"),
            new Mapping("asn", "asn"),
            new Mapping("as_owner", "as_owner"),
            new Mapping("as-owner", "as_owner"),
            new Mapping("cidr", "cidr"),
            new Mapping("ip_country", "country_code"),
            new Mapping("geo_region", "geo_region"),
            new Mapping("geo_city", "geo_city"),
            new Mapping("protocols", "protocols"),
            new Mapping("ports", "ports"));

    private static final List<Mapping> WEB_FIELDS = List.of(
            new Mapping("status_message", "status"),
            new Mapping("categories", "categories"),
            new Mapping("domain_grey", "domain_grey"));

    private static final List<Mapping> FILE_FIELDS = List.of(
            new Mapping("severity", "severity"),
            new Mapping("confidence", "confidence"),
            new Mapping("popularity", "popularity"),
            new Mapping("tags", "tags"),
            new Mapping("first_seen", "first_seen"),
            new Mapping("timestamp", "last_seen"),
            new Mapping("threat_label", "threat_label"),
            new Mapping("threat_type", "threat_type"),
            new Mapping("threat_family", "threat_family"),
            new Mapping("actor_name", "actor_name"),
            new Mapping("suspicious_entry", "suspicious"),
            new Mapping("file_format", "file_format"),
            new Mapping("file_size", "file_size"),
            new Mapping("md5", "file_md5"),
            new Mapping("sha1", "file_sha1"),
            new Mapping("sha256", "file_sha256"),
            new Mapping("file_names", "file_names"),
            new Mapping("mitre_attack", "mitre_attack"));

    private static final List<Mapping> CVE_FIELDS = List.of(
            new Mapping("cve", "cve"),
            new Mapping("publish_datetime", "cve_published"),
            new Mapping("vendor_name", "cve_vendors"),
            new Mapping("product_name", "cve_products"),
            new Mapping("cisa_known_exploited", "cve_cisa_known_exploited"),
            new Mapping("EPSS_score", "cve_epss_score"),
            new Mapping("description", "cve_description"));

    private BitdefenderFieldMapper() {
    }

    static ImmutableMap<String, Object> map(Indicator indicator, Map<Object, Object> record) {
        final ImmutableMap.Builder<String, Object> fields = ImmutableMap.builder();
        if (indicator != Indicator.CVE) {
            fields.put(THREAT_INDICATED, Boolean.TRUE.equals(record.get(BitdefenderIntelDataAdapter.THREAT_INDICATED)));
        }

        final List<Mapping> mappings = switch (indicator) {
            case IP -> IP_FIELDS;
            case DOMAIN, URL -> WEB_FIELDS;
            case FILE -> FILE_FIELDS;
            case CVE -> CVE_FIELDS;
        };
        final Set<String> written = new HashSet<>();
        for (Mapping mapping : mappings) {
            final Object value = convert(mapping.source(), record.get(mapping.source()));
            if (value != null && written.add(mapping.target())) {
                fields.put(PREFIX + mapping.target(), value);
            }
        }

        if (indicator == Indicator.IP || indicator == Indicator.FILE) {
            final String cves = joinNested(record.get("exploited_vulnerabilities"), "cve_id");
            if (cves != null) {
                fields.put(PREFIX + "cve_ids", cves);
            }
        }
        if (indicator == Indicator.CVE && record.get("CVSS_score") instanceof Map<?, ?> cvss) {
            putNumber(fields, "cve_cvss_v3", cvss.get("v3"));
            putNumber(fields, "cve_cvss_v2", cvss.get("v2"));
        }
        return fields.build();
    }

    private static void putNumber(ImmutableMap.Builder<String, Object> fields, String target, Object value) {
        if (value instanceof Number) {
            fields.put(PREFIX + target, value);
        }
    }

    private static Object convert(String source, Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Collection<?> collection) {
            final String joined = collection.stream()
                    .filter(Objects::nonNull)
                    .map(String::valueOf)
                    .collect(Collectors.joining(", "));
            return joined.isEmpty() ? null : joined;
        }
        if (value instanceof Map) {
            return null;
        }
        if (("first_seen".equals(source) || "timestamp".equals(source)) && value instanceof Number epochSeconds) {
            return Instant.ofEpochSecond(epochSeconds.longValue()).toString();
        }
        if (value instanceof String string) {
            return string.isBlank() ? null : string;
        }
        return value;
    }

    private static String joinNested(Object list, String key) {
        if (!(list instanceof Collection<?> collection)) {
            return null;
        }
        final String joined = collection.stream()
                .filter(Map.class::isInstance)
                .map(item -> ((Map<?, ?>) item).get(key))
                .filter(Objects::nonNull)
                .map(String::valueOf)
                .collect(Collectors.joining(", "));
        return joined.isEmpty() ? null : joined;
    }
}
