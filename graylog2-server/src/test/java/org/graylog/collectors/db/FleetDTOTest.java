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

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mongodb.MongoClientSettings;
import org.bson.BsonDocument;
import org.bson.BsonDocumentReader;
import org.bson.BsonDocumentWriter;
import org.bson.BsonString;
import org.bson.codecs.DecoderContext;
import org.bson.codecs.EncoderContext;
import org.graylog2.bindings.providers.MongoJackObjectMapperProvider;
import org.graylog2.database.jackson.CustomJacksonCodecRegistry;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.graylog2.shared.utilities.StringUtils.f;

class FleetDTOTest {
    private final ObjectMapper objectMapper = new ObjectMapperProvider().get();

    @Test
    void jsonRoundTrip() throws Exception {
        final var now = Instant.now();
        final var fleet = FleetDTO.builder()
                .id("fleet-id-1")
                .name("My Fleet")
                .description("A test fleet")
                .createdAt(now)
                .updatedAt(now)
                .build();

        final var json = objectMapper.writeValueAsString(fleet);
        final var deserialized = objectMapper.readValue(json, FleetDTO.class);

        assertThat(deserialized).isEqualTo(fleet);
        assertThat(deserialized.name()).isEqualTo("My Fleet");
        assertThat(deserialized.description()).isEqualTo("A test fleet");
        assertThat(deserialized.createdAt()).isEqualTo(now);
        assertThat(deserialized.updatedAt()).isEqualTo(now);
    }

    @Test
    void stringFormatDoesNotChangeRestApi() throws Exception {
        final var instant = Instant.parse("2024-06-15T10:30:00.120Z");
        final var fleet = FleetDTO.builder().name("My Fleet").createdAt(instant).updatedAt(instant).build();

        final var json = objectMapper.readTree(objectMapper.writeValueAsString(fleet));
        assertThat(json.get(FleetDTO.FIELD_CREATED_AT).asText()).isEqualTo("2024-06-15T10:30:00.120Z");

        for (String value : List.of("2024-06-15T10:30:00.120Z", "2024-06-15T10:30:00.120+0000",
                "2024-06-15T12:30:00.120+02:00")) {
            final var input = f("{\"name\":\"My Fleet\",\"created_at\":\"%s\",\"updated_at\":\"%s\"}", value, value);
            assertThat(objectMapper.readValue(input, FleetDTO.class).createdAt()).as(value).isEqualTo(instant);
        }
    }

    @Test
    void storesTimestampsAsIsoStringsInMongoDb() {
        final var instant = Instant.parse("2024-06-15T10:30:00.123456789Z");
        final var codecRegistry = new CustomJacksonCodecRegistry(
                new MongoJackObjectMapperProvider(objectMapper).get(), MongoClientSettings.getDefaultCodecRegistry());
        final var codec = codecRegistry.get(FleetDTO.class);
        final var fleet = FleetDTO.builder().name("My Fleet").createdAt(instant).updatedAt(instant).build();

        final var document = new BsonDocument();
        codec.encode(new BsonDocumentWriter(document), fleet, EncoderContext.builder().build());

        assertThat(document.get(FleetDTO.FIELD_CREATED_AT)).isEqualTo(new BsonString("2024-06-15T10:30:00.123456789Z"));
        assertThat(document.get(FleetDTO.FIELD_UPDATED_AT)).isEqualTo(new BsonString("2024-06-15T10:30:00.123456789Z"));
        assertThat(codec.decode(new BsonDocumentReader(document), DecoderContext.builder().build())).isEqualTo(fleet);
    }
}
