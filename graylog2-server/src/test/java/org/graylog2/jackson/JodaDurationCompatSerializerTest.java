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

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.module.jsonSchema.jakarta.JsonSchema;
import com.fasterxml.jackson.module.jsonSchema.jakarta.JsonSchemaGenerator;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.joda.time.Duration;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JodaDurationCompatSerializerTest {
    private final ObjectMapper mapper = new ObjectMapperProvider().get();

    @Test
    void serializesMilliseconds() throws Exception {
        assertThat(mapper.writeValueAsString(Duration.standardSeconds(5))).isEqualTo("5000");
    }

    @Test
    void describesSchemaAsInteger() throws Exception {
        final JsonSchema schema = new JsonSchemaGenerator(mapper).generateSchema(Duration.class);

        assertThat(schema.isIntegerSchema()).isTrue();
    }
}
