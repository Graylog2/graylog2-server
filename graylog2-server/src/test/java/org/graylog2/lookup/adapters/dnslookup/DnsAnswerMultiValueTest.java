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
package org.graylog2.lookup.adapters.dnslookup;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.commons.beanutils.PropertyUtils;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DnsAnswerMultiValueTest {
    private final ObjectMapper objectMapper = new ObjectMapperProvider().get();

    @Test
    void txtAnswersAreAccessibleByJsonFieldName() throws Exception {
        final List<TxtDnsAnswer> answers = List.of(TxtDnsAnswer.builder().value("15169 | US | GOOGLE.").dnsTTL(300).build());

        final List<Map<String, Object>> multiValue = TxtDnsAnswer.convertToMultiValue(answers);

        assertThat(PropertyUtils.getProperty(multiValue.getFirst(), "value")).isEqualTo("15169 | US | GOOGLE.");
        assertThat(PropertyUtils.getProperty(multiValue.getFirst(), "dns_ttl")).isEqualTo(300L);
        assertThat(objectMapper.writeValueAsString(multiValue)).isEqualTo(objectMapper.writeValueAsString(answers));
    }

    @Test
    void entriesAreReadOnly() {
        final Map<String, Object> txtEntry = TxtDnsAnswer.convertToMultiValue(
                List.of(TxtDnsAnswer.builder().value("text").dnsTTL(300).build())).getFirst();
        final Map<String, Object> addressEntry = ADnsAnswer.convertToMultiValue(
                List.of(ADnsAnswer.builder().ipAddress("10.0.0.1").dnsTTL(60).build())).getFirst();

        assertThatThrownBy(() -> txtEntry.put("key", "value")).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> addressEntry.put("key", "value")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void addressAnswersAreAccessibleByJsonFieldName() throws Exception {
        final List<ADnsAnswer> answers = List.of(
                ADnsAnswer.builder().ipAddress("10.0.0.1").dnsTTL(60).build(),
                ADnsAnswer.builder().ipAddress("2001:db8::1").ipVersion("IPv6").dnsTTL(120).build());

        final List<Map<String, Object>> multiValue = ADnsAnswer.convertToMultiValue(answers);

        assertThat(PropertyUtils.getProperty(multiValue.get(0), "ip_address")).isEqualTo("10.0.0.1");
        assertThat(multiValue.get(0)).doesNotContainKey("ip_version");
        assertThat(PropertyUtils.getProperty(multiValue.get(1), "ip_version")).isEqualTo("IPv6");
        assertThat(PropertyUtils.getProperty(multiValue.get(1), "dns_ttl")).isEqualTo(120L);
        assertThat(objectMapper.writeValueAsString(multiValue)).isEqualTo(objectMapper.writeValueAsString(answers));
    }
}
