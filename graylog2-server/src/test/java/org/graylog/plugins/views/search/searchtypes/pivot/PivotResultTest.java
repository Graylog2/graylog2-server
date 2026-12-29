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
package org.graylog.plugins.views.search.searchtypes.pivot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.collect.ImmutableList;
import org.graylog2.plugin.indexer.searches.timeranges.AbsoluteRange;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PivotResultTest {
    private final ObjectMapper objectMapper = new ObjectMapperProvider().get();

    // The frontend detects empty number widgets by `total: 0`, so it must not be dropped by `NON_EMPTY`.
    @Test
    void serializesTotalOfZero() throws Exception {
        final PivotResult result = PivotResult.builder()
                .id("pivot-1")
                .rows(ImmutableList.of())
                .total(0)
                .effectiveTimerange(AbsoluteRange.create("2026-11-30T00:00:00.000Z", "2026-11-30T01:00:00.000Z"))
                .build();

        final String json = objectMapper.writeValueAsString(result);
        final JsonNode tree = objectMapper.readTree(json);

        assertThat(json).contains("\"total\":0");
        assertThat(tree.has("total")).isTrue();
        assertThat(tree.get("total").asLong()).isZero();
    }

    @Test
    void serializesEmptyFlagOnlyForValuesOfEmptyBuckets() throws Exception {
        final PivotResult.Value value = PivotResult.Value.create(List.of("count()"), 0, false, "col-leaf");
        final PivotResult.Value emptyValue = PivotResult.Value.create(List.of("count()"), 0, false, "col-leaf", true);

        final String json = objectMapper.writeValueAsString(value);
        final String emptyJson = objectMapper.writeValueAsString(emptyValue);

        assertThat(objectMapper.readTree(json).has("empty")).isFalse();
        assertThat(objectMapper.readTree(emptyJson).get("empty").asBoolean()).isTrue();
        assertThat(objectMapper.readValue(json, PivotResult.Value.class)).isEqualTo(value);
        assertThat(objectMapper.readValue(emptyJson, PivotResult.Value.class)).isEqualTo(emptyValue);
    }
}
