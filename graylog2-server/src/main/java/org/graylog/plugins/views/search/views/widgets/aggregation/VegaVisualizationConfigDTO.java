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

import com.fasterxml.jackson.annotation.JsonClassDescription;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.fasterxml.jackson.annotation.JsonTypeName;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.google.auto.value.AutoValue;

@AutoValue
@JsonClassDescription("Vega: renders the aggregation with a user-supplied Vega specification. The rows of the "
        + "aggregation are provided as the data set named \"aggregation\", one record per row with a property for "
        + "every group-by and metric.")
@JsonTypeName(VegaVisualizationConfigDTO.NAME)
@JsonDeserialize(builder = VegaVisualizationConfigDTO.Builder.class)
public abstract class VegaVisualizationConfigDTO implements VisualizationConfigDTO {
    public static final String NAME = "vega";
    private static final String FIELD_SPEC = "spec";

    // Kept as a string: Vega specifications contain keys like "$schema", which MongoDB does not accept.
    @JsonPropertyDescription("The Vega specification, as a JSON string. Its data set named \"aggregation\" is "
            + "replaced by the rows of the aggregation.")
    @JsonProperty(FIELD_SPEC)
    public abstract String spec();

    public static Builder builder() {
        return Builder.create();
    }

    public abstract Builder toBuilder();

    @AutoValue.Builder
    public static abstract class Builder {

        @JsonCreator
        public static Builder create() {
            return new AutoValue_VegaVisualizationConfigDTO.Builder()
                    .spec("");
        }

        @JsonProperty(FIELD_SPEC)
        public abstract Builder spec(String spec);

        public abstract VegaVisualizationConfigDTO build();
    }
}
