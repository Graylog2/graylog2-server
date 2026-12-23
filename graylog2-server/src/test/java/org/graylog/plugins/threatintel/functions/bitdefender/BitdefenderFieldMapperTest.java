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

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.io.Resources;
import org.graylog.plugins.threatintel.adapters.bitdefender.BitdefenderIntelDataAdapter.Indicator;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class BitdefenderFieldMapperTest {
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static Map<Object, Object> record(String fixture, boolean threatIndicated) throws IOException {
        final Map<String, Map<Object, Object>> wrapped = OBJECT_MAPPER.readValue(
                Resources.getResource("org/graylog/plugins/threatintel/adapters/bitdefender/" + fixture),
                new TypeReference<>() {});
        final Map<Object, Object> record = new HashMap<>(wrapped.values().iterator().next());
        record.put("threat_indicated", threatIndicated);
        return record;
    }

    @Test
    void mapsIpRecord() throws IOException {
        final Map<String, Object> fields = BitdefenderFieldMapper.map(Indicator.IP, record("ip-malicious.json", true));

        assertThat(fields)
                .containsEntry("bitdefender_threat_indicated", true)
                .containsEntry("bitdefender_severity", 50)
                .containsEntry("bitdefender_confidence", 70)
                .containsEntry("bitdefender_tags", "Phishing, TOR")
                .containsEntry("bitdefender_flags", "indirect_verdict")
                .containsEntry("bitdefender_first_seen", "2026-02-13T16:34:09Z")
                .containsEntry("bitdefender_asn", 64500)
                .containsEntry("bitdefender_as_owner", "Owner Example")
                .containsEntry("bitdefender_country_code", "MY")
                .containsEntry("bitdefender_geo_region", "Selangor")
                .containsEntry("bitdefender_geo_city", "Shah Alam")
                .containsEntry("bitdefender_cve_ids", "CVE-2017-0143")
                // Nested structures are not copied into messages
                .doesNotContainKeys("bitdefender_related_indicators", "bitdefender_affected_countries");
    }

    @Test
    void mapsCleanIpRecord() {
        final Map<String, Object> fields = BitdefenderFieldMapper.map(Indicator.IP,
                Map.of("ioc_type", "ip", "status_code", 0, "threat_indicated", false));
        assertThat(fields).containsExactly(Map.entry("bitdefender_threat_indicated", false));
    }

    @Test
    void mapsWebAndFileRecords() throws IOException {
        assertThat(BitdefenderFieldMapper.map(Indicator.URL, record("url-malicious.json", true)))
                .containsEntry("bitdefender_threat_indicated", true)
                .containsEntry("bitdefender_status", "phishing, malware")
                .containsEntry("bitdefender_categories", "onlinephotos")
                .containsEntry("bitdefender_domain_grey", true);

        assertThat(BitdefenderFieldMapper.map(Indicator.FILE, record("file-malicious.json", true)))
                .containsEntry("bitdefender_threat_label", "Gen:Variant.Doina.108878")
                .containsEntry("bitdefender_threat_family", "expiro")
                .containsEntry("bitdefender_mitre_attack", "T1112, T1055.011")
                .containsEntry("bitdefender_file_names", "file.exe")
                .containsEntry("bitdefender_file_size", 2358232)
                .containsEntry("bitdefender_file_md5", "39ab0a1f36b6303eb199b4cae4f5a02a")
                .containsEntry("bitdefender_file_sha1", "672ea70bd2e0b53dac1185ac9d299d5d6ccd4632")
                .containsEntry("bitdefender_file_sha256", "65105e19fed1126655b6c51fc6dbd4939c7fc397ce966c4792a0fb283b2d8280");
    }

    @Test
    void mapsCveRecord() throws IOException {
        final Map<Object, Object> cve = OBJECT_MAPPER.readValue(
                Resources.getResource("org/graylog/plugins/threatintel/adapters/bitdefender/cve.json"),
                new TypeReference<>() {});
        final Map<String, Object> fields = BitdefenderFieldMapper.map(Indicator.CVE, cve);

        assertThat(fields)
                .containsEntry("bitdefender_cve", "CVE-2017-11882")
                .containsEntry("bitdefender_cve_vendors", "Microsoft")
                .containsEntry("bitdefender_cve_cisa_known_exploited", true)
                .containsEntry("bitdefender_cve_cvss_v3", 7.8)
                .containsEntry("bitdefender_cve_cvss_v2", 9.3)
                .doesNotContainKey("bitdefender_threat_indicated");
    }
}
