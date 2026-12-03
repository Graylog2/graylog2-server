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
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.deser.std.DelegatingDeserializer;
import com.fasterxml.jackson.datatype.jsr310.deser.InstantDeserializer;

import java.io.IOException;
import java.time.Instant;
import java.util.Date;

/**
 * Reads {@link Instant} values from BSON dates, ISO-8601 strings and numbers.
 * <p>
 * Registered globally on the MongoDB object mapper in {@code MongoJackObjectMapperProvider}, so it doesn't need to be
 * referenced explicitly.
 * <p>
 * BSON dates are converted directly. Everything else is read by Jackson's {@link InstantDeserializer}, which applies
 * the field's {@link JsonFormat}. Jackson replaces that deserializer with a field-specific copy for some formats,
 * for example {@code lenient}. Those copies can't read BSON dates, so each copy is wrapped again.
 */
public final class MongoInstantDeserializer extends DelegatingDeserializer {
    public MongoInstantDeserializer() {
        this(InstantDeserializer.INSTANT);
    }

    private MongoInstantDeserializer(JsonDeserializer<?> delegate) {
        super(delegate);
    }

    @Override
    protected JsonDeserializer<?> newDelegatingInstance(JsonDeserializer<?> delegate) {
        return new MongoInstantDeserializer(delegate);
    }

    @Override
    public Object deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
        if (p.hasToken(JsonToken.VALUE_EMBEDDED_OBJECT) && p.getEmbeddedObject() instanceof Date date) {
            return date.toInstant();
        }
        return super.deserialize(p, ctxt);
    }
}
