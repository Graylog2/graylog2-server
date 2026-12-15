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
package org.graylog.plugins.views.search.views.widgets.aggregation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.NamedType;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class VegaVisualizationConfigDTOTest {
    private final ObjectMapper objectMapper = new ObjectMapperProvider(
            getClass().getClassLoader(),
            Set.of(new NamedType(VegaVisualizationConfigDTO.class, VegaVisualizationConfigDTO.NAME)))
            .get();

    @Test
    void deserializesVegaVisualizationConfigFromAggregationConfig() throws Exception {
        final String json = """
                {
                  "row_pivots": [],
                  "column_pivots": [],
                  "series": [],
                  "sort": [],
                  "visualization": "vega",
                  "visualization_config": {
                    "spec": "{\\"$schema\\": \\"https://vega.github.io/schema/vega/v6.json\\", \\"marks\\": []}"
                  }
                }
                """;

        final AggregationConfigDTO config = objectMapper.readValue(json, AggregationConfigDTO.class);

        assertThat(config.visualization()).isEqualTo("vega");
        assertThat(config.visualizationConfig()).isEqualTo(VegaVisualizationConfigDTO.builder()
                .spec("{\"$schema\": \"https://vega.github.io/schema/vega/v6.json\", \"marks\": []}")
                .build());
    }

    @Test
    void defaultsToEmptySpec() throws Exception {
        assertThat(objectMapper.readValue("{}", VegaVisualizationConfigDTO.class).spec()).isEmpty();
    }
}
