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
package org.graylog.plugins.views.search.errors;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

@JsonSubTypes({
        @JsonSubTypes.Type(name = "query", value = QueryError.class),
        @JsonSubTypes.Type(name = "query_time_range_limit", value = QueryTimeRangeLimitError.class),
        @JsonSubTypes.Type(name = "search_type", value = SearchTypeError.class),
        @JsonSubTypes.Type(name = "search_type_time_range_limit", value = SearchTypeTimeRangeLimitError.class),
        @JsonSubTypes.Type(name = "unbound_parameter", value = UnboundParameterError.class),
        @JsonSubTypes.Type(name = "result_window_limit", value = ResultWindowLimitError.class),
        @JsonSubTypes.Type(name = "search_type_aborted", value = SearchTypeAbortedError.class),
        @JsonSubTypes.Type(name = "simple_error", value = SimpleSearchError.class),
})
@JsonTypeInfo(property = "type", use= JsonTypeInfo.Id.NAME)
@JsonInclude(value = JsonInclude.Include.NON_EMPTY)
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.PUBLIC_ONLY)
public interface SearchError {
    @JsonProperty("description")
    String description();

    default boolean fatal() { return false; }

    /**
     * Whether this error was caused by the request rather than by the server, for example a query that
     * uses a parameter the search does not declare. When a {@link SearchException} carrying such an error
     * reaches the REST layer, it is answered with a 400 instead of a 500.
     */
    default boolean clientError() { return false; }
}
