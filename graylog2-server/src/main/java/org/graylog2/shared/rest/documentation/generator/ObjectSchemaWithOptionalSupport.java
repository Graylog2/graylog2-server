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
package org.graylog2.shared.rest.documentation.generator;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.BeanProperty;
import com.fasterxml.jackson.module.jsonSchema.jakarta.JsonSchema;
import com.fasterxml.jackson.module.jsonSchema.jakarta.types.ObjectSchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;

public class ObjectSchemaWithOptionalSupport extends ObjectSchema {
    private static final Set<Class<?>> OPTIONAL_TYPES = Set.of(Optional.class, OptionalInt.class, OptionalLong.class, OptionalDouble.class);

    public static final String ONE_OF = "one_of";
    public static final String DISCRIMINATOR = "discriminator";
    public static final String DISCRIMINATOR_PROPERTY_NAME = "property_name";
    public static final String DISCRIMINATOR_MAPPING = "mapping";

    // The subtypes of a polymorphic type, from @Schema(oneOf = ...) or @JsonSubTypes. Not the inherited "oneOf", which
    // holds plain objects and loses the schema type of its entries.
    @JsonProperty(ONE_OF)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<JsonSchema> subtypes;

    @JsonProperty(DISCRIMINATOR)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Map<String, Object> discriminator;

    public void setSubtypes(List<JsonSchema> subtypes, @Nullable Map<String, Object> discriminator) {
        this.subtypes = subtypes;
        this.discriminator = discriminator;
    }

    // A property marked as required, e.g. an id that is only missing before an entity is created, stays required.
    // One marked as not required, e.g. a primitive with a default, is optional.
    @Override
    public void putOptionalProperty(BeanProperty property, JsonSchema jsonSchema) {
        final Schema schema = property.getAnnotation(Schema.class);
        final Schema.RequiredMode requiredMode = schema != null ? schema.requiredMode() : Schema.RequiredMode.AUTO;
        final boolean optional = switch (requiredMode) {
            case REQUIRED -> false;
            case NOT_REQUIRED -> true;
            case AUTO -> OPTIONAL_TYPES.contains(property.getType().getRawClass()) || isNullable(property);
        };
        if (optional) {
            jsonSchema.setRequired(false);
        }
        super.putOptionalProperty(property, jsonSchema);
    }

    // Used by custom serializers that describe their properties by name.
    @Override
    public void putOptionalProperty(String name, JsonSchema jsonSchema) {
        jsonSchema.setRequired(false);
        super.putOptionalProperty(name, jsonSchema);
    }

    private static boolean isNullable(BeanProperty property) {
        return property.getAnnotation(Nullable.class) != null
                || property.getAnnotation(javax.annotation.Nullable.class) != null;
    }
}
