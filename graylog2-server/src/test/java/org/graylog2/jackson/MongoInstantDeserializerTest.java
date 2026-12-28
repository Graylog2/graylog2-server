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
package org.graylog2.jackson;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.OptBoolean;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.util.TokenBuffer;
import jakarta.annotation.Nullable;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

class MongoInstantDeserializerTest {
    private static final Instant INSTANT = Instant.parse("2016-12-13T14:00:00.123Z");

    private final ObjectMapper objectMapper = new ObjectMapperProvider().get();

    @Test
    void readsIsoString() throws Exception {
        final DefaultFormat value = objectMapper.readValue("{\"instant\":\"2016-12-13T14:00:00.123456789Z\"}",
                DefaultFormat.class);

        assertThat(value.instant()).isEqualTo(Instant.parse("2016-12-13T14:00:00.123456789Z"));
    }

    @Test
    void readsDecimalNumber() throws Exception {
        final DefaultFormat value = objectMapper.readValue("{\"instant\":1481637600.123456789}", DefaultFormat.class);

        assertThat(value.instant()).isEqualTo(Instant.parse("2016-12-13T14:00:00.123456789Z"));
    }

    @Test
    void readsNull() throws Exception {
        final DefaultFormat value = objectMapper.readValue("{\"instant\":null}", DefaultFormat.class);

        assertThat(value.instant()).isNull();
    }

    @Test
    void readsEmbeddedDate() throws Exception {
        assertThat(readEmbedded(Date.from(INSTANT), DefaultFormat.class).instant()).isEqualTo(INSTANT);
    }

    @Test
    void readsEmbeddedInstant() throws Exception {
        assertThat(readEmbedded(INSTANT, DefaultFormat.class).instant()).isEqualTo(INSTANT);
    }

    @Test
    void readsEmbeddedDateWithFormatThatReplacesJacksonDeserializer() throws Exception {
        assertThat(readEmbedded(Date.from(INSTANT), ExplicitLeniencyFormat.class).instant()).isEqualTo(INSTANT);
    }

    @Test
    void readsStringWithPattern() throws Exception {
        final PatternFormat value = objectMapper.readValue("{\"instant\":\"2016-12-13 14:00:00.123\"}",
                PatternFormat.class);

        assertThat(value.instant()).isEqualTo(INSTANT);
    }

    private <T> T readEmbedded(Object embedded, Class<T> type) throws IOException {
        try (TokenBuffer buffer = new TokenBuffer(objectMapper, false)) {
            buffer.writeStartObject();
            buffer.writeFieldName("instant");
            buffer.writeEmbeddedObject(embedded);
            buffer.writeEndObject();
            return objectMapper.readValue(buffer.asParser(), type);
        }
    }

    record DefaultFormat(@Nullable
                         @JsonDeserialize(using = MongoInstantDeserializer.class)
                         @JsonProperty("instant") Instant instant) {
    }

    // Any explicit lenient value, TRUE or FALSE, makes Jackson replace its deserializer.
    record ExplicitLeniencyFormat(@JsonFormat(lenient = OptBoolean.FALSE)
                                  @JsonDeserialize(using = MongoInstantDeserializer.class)
                                  @JsonProperty("instant") Instant instant) {
    }

    record PatternFormat(@JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS", timezone = "UTC")
                         @JsonDeserialize(using = MongoInstantDeserializer.class)
                         @JsonProperty("instant") Instant instant) {
    }
}
