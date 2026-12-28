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
    void roundTripsRowTimeInterval() throws Exception {
        final PivotResult result = PivotResult.builder()
                .id("pivot-1")
                .rows(ImmutableList.of())
                .total(5)
                .effectiveTimerange(AbsoluteRange.create("2026-11-30T00:00:00.000Z", "2026-11-30T01:00:00.000Z"))
                .rowTimeInterval(new PivotResult.RowTimeInterval(15, "m", "Europe/Berlin", false))
                .build();

        final String json = objectMapper.writeValueAsString(result);

        assertThat(objectMapper.readTree(json).get("row_time_interval").toString()).isEqualTo("{\"quantity\":15,\"unit\":\"m\",\"timezone\":\"Europe/Berlin\",\"all_messages\":false}");
        assertThat(objectMapper.readValue(json, PivotResult.class).rowTimeInterval()).isEqualTo(new PivotResult.RowTimeInterval(15, "m", "Europe/Berlin", false));
    }
}
