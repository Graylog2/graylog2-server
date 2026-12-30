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
package org.graylog.plugins.views.search.rest.exceptionmappers;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonTypeName;
import org.graylog.plugins.views.search.errors.SearchError;
import org.graylog2.plugin.rest.GenericError;

/**
 * Error body for a {@link org.graylog.plugins.views.search.errors.SearchException} caused by the request.
 * <p>
 * It keeps the {@code "type": "ApiError"} and {@code "message"} of {@link org.graylog2.plugin.rest.ApiError},
 * which clients already handle, and adds the structured search error (its own {@code type}, the query id and,
 * for example, the parameter name).
 */
@JsonTypeName("ApiError")
public record SearchApiError(@JsonProperty("message") String message,
                             @JsonProperty("search_error") SearchError searchError) implements GenericError {
}
