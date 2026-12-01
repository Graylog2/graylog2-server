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
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.BeanProperty;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.ser.ContextualSerializer;
import com.fasterxml.jackson.databind.ser.std.StdScalarSerializer;
import com.fasterxml.jackson.datatype.jsr310.ser.InstantSerializer;

import java.io.IOException;
import java.time.Instant;
import java.util.Date;

/**
 * Writes {@link Instant} values as BSON dates.
 * <p>
 * Registered globally on the MongoDB object mapper in
 * {@link org.graylog2.bindings.providers.MongoJackObjectMapperProvider}, so it doesn't need to be referenced
 * explicitly. There is no corresponding deserializer, because MongoJack always registers its own {@code Instant}
 * deserializer, which reads BSON dates, ISO-8601 strings and numbers.
 * <p>
 * BSON dates have millisecond precision. Fields with an explicit {@link JsonFormat} shape or pattern, such as
 * {@code @JsonFormat(shape = JsonFormat.Shape.STRING)} or {@code @JsonFormat(shape = JsonFormat.Shape.NUMBER)},
 * are written by Jackson's {@link InstantSerializer} instead, which keeps nanosecond precision.
 * {@link JsonFormat.Shape#NATURAL} asks for the default representation, so it is written as a BSON date as well.
 * <p>
 * MongoJack can also write {@code Instant} values as BSON dates
 * ({@code MongoJackModuleFeature.WRITE_INSTANT_AS_BSON_DATE}), but only if
 * {@link com.fasterxml.jackson.databind.SerializationFeature#WRITE_DATE_TIMESTAMPS_AS_NANOSECONDS} is disabled.
 * That feature applies to the whole mapper: other {@code java.time} values written as numbers or arrays, such as a
 * {@code Duration} with {@code @JsonFormat(shape = NUMBER)}, would then be written in milliseconds but still be read
 * as seconds or nanoseconds. This serializer only changes {@code Instant} values.
 */
public final class MongoInstantSerializer extends StdScalarSerializer<Instant> implements ContextualSerializer {
    public MongoInstantSerializer() {
        super(Instant.class);
    }

    @Override
    public JsonSerializer<?> createContextual(SerializerProvider provider, BeanProperty property)
            throws JsonMappingException {
        final JsonFormat.Value format = findFormatOverrides(provider, property, handledType());
        final boolean explicitShape = format.hasShape() && format.getShape() != JsonFormat.Shape.NATURAL;
        if (explicitShape || format.hasPattern()) {
            return InstantSerializer.INSTANCE.createContextual(provider, property);
        }
        return this;
    }

    @Override
    public void serialize(Instant instant, JsonGenerator jsonGenerator,
                          SerializerProvider serializerProvider) throws IOException {
        jsonGenerator.writeObject(Date.from(instant));
    }
}
