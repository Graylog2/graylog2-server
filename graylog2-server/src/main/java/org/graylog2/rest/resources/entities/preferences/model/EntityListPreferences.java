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
package org.graylog2.rest.resources.entities.preferences.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.annotation.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@JsonInclude(JsonInclude.Include.NON_ABSENT)
public record EntityListPreferences(@JsonProperty("display_name") @Nullable String displayName,
                                    @JsonProperty("attributes") @Nullable Map<String, Attribute> attributes,
                                    @JsonProperty("order") @Nullable List<String> order,
                                    @JsonProperty("per_page") @Nullable Integer perPage,
                                    @JsonProperty("sort") @Nullable SortPreferences sort,
                                    @JsonProperty("slicing") @Nullable SlicingPreferences slicing,
                                    @JsonProperty("custom_preferences") @Nullable Map<String, Object> customPreferences,
                                    @JsonProperty("priority") @Nullable Integer priority,
                                    @JsonProperty("filters") @Nullable List<String> filters,
                                    @JsonProperty("metrics") @Nullable List<String> metrics) {

    public enum DisplayStatus {
        show,
        hide
    }

    @JsonInclude(JsonInclude.Include.NON_ABSENT)
    public record Attribute(@JsonProperty("status") DisplayStatus status,
                            @JsonProperty("width") Optional<Integer> width) {}
}
