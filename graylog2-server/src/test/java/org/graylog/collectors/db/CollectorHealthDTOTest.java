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
package org.graylog.collectors.db;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mongodb.MongoClientSettings;
import org.bson.BsonDateTime;
import org.bson.BsonDocument;
import org.bson.BsonDocumentWriter;
import org.bson.codecs.EncoderContext;
import org.graylog2.bindings.providers.MongoJackObjectMapperProvider;
import org.graylog2.database.jackson.CustomJacksonCodecRegistry;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class CollectorHealthDTOTest {
    private static final Instant INSTANT = Instant.parse("2024-06-15T10:30:00.120Z");

    private final ObjectMapper restObjectMapper = new ObjectMapperProvider().get();

    private final CollectorHealthDTO health = CollectorHealthDTO.builder()
            .healthyChangedAt(INSTANT)
            .componentHealth(ComponentHealthDTO.builder()
                    .healthy(true)
                    .startTime(INSTANT)
                    .statusTime(INSTANT)
                    .build())
            .build();

    @Test
    void writesIsoInstantsToRestApi() {
        final JsonNode json = restObjectMapper.valueToTree(health);

        assertThat(json.path("healthy_changed_at").asText()).isEqualTo("2024-06-15T10:30:00.120Z");
        assertThat(json.path("component_health").path("start_time").asText()).isEqualTo("2024-06-15T10:30:00.120Z");
        assertThat(json.path("component_health").path("status_time").asText()).isEqualTo("2024-06-15T10:30:00.120Z");
    }

    @Test
    void readsBothOffsetNotationsFromRestApi() throws Exception {
        // "+0000" is what the REST API returned for these fields before they used the default Instant format.
        final String json = """
                {
                  "healthy_changed_at": "2024-06-15T10:30:00.120+0000",
                  "component_health": {
                    "healthy": true,
                    "start_time": "2024-06-15T10:30:00.120Z",
                    "status_time": "2024-06-15T10:30:00.120+00:00"
                  }
                }
                """;

        assertThat(restObjectMapper.readValue(json, CollectorHealthDTO.class)).isEqualTo(health);
    }

    @Test
    void writesBsonDatesToMongoDb() {
        final var codecRegistry = new CustomJacksonCodecRegistry(
                new MongoJackObjectMapperProvider(restObjectMapper).get(),
                MongoClientSettings.getDefaultCodecRegistry());
        final BsonDocument document = new BsonDocument();

        codecRegistry.get(CollectorHealthDTO.class)
                .encode(new BsonDocumentWriter(document), health, EncoderContext.builder().build());

        final BsonDateTime expected = new BsonDateTime(INSTANT.toEpochMilli());
        assertThat(document.get("healthy_changed_at")).isEqualTo(expected);
        assertThat(document.getDocument("component_health").get("start_time")).isEqualTo(expected);
        assertThat(document.getDocument("component_health").get("status_time")).isEqualTo(expected);
    }
}
