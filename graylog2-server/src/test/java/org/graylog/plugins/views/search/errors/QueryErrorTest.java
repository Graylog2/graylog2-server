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

import com.fasterxml.jackson.databind.ObjectMapper;
import org.graylog.plugins.views.search.Query;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class QueryErrorTest {
    private final Query query = Query.emptyRoot().toBuilder().id("query-1").build();

    @Test
    void keepsExceptionAndUsesClassNameIfRootCauseHasNoMessage() {
        final RuntimeException exception = new RuntimeException(new IllegalStateException());

        final QueryError error = new QueryError(query, exception);

        assertThat(error.description()).isEqualTo("java.lang.IllegalStateException");
        assertThat(error.throwable()).isSameAs(exception);
        assertThat(error.backtrace()).contains("java.lang.RuntimeException");
    }

    @Test
    void usesRootCauseMessageAsDescription() {
        final QueryError error = new QueryError(query, new RuntimeException("outer", new IllegalStateException("Connection refused")));

        assertThat(error.description()).isEqualTo("Connection refused.");
    }

    @Test
    void searchTypeErrorKeepsException() {
        final RuntimeException exception = new RuntimeException();

        final SearchTypeError error = new SearchTypeError(query, "search-type-1", exception);

        assertThat(error.description()).isEqualTo("java.lang.RuntimeException");
        assertThat(error.throwable()).isSameAs(exception);
    }

    @Test
    void doesNotSerializeBacktrace() throws Exception {
        final ObjectMapper objectMapper = new ObjectMapperProvider().get();

        final String json = objectMapper.writeValueAsString(new SearchTypeError(query, "search-type-1", new RuntimeException("boom")));

        assertThat(json)
                .contains("\"description\":\"boom.\"")
                .contains("\"search_type_id\":\"search-type-1\"")
                .doesNotContain("backtrace")
                .doesNotContain("throwable");
    }
}
