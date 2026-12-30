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
package org.graylog.plugins.views.search.validation.validators;

import org.graylog.plugins.views.search.Query;
import org.graylog.plugins.views.search.errors.SearchException;
import org.graylog.plugins.views.search.errors.SearchTypeError;
import org.graylog.plugins.views.search.validation.ValidationMessage;
import org.graylog.plugins.views.search.validation.ValidationType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ValidationErrorsTest {
    @Test
    void searchExceptionWithoutParameterErrorIsReportedAsGenericError() {
        final SearchException exception = new SearchException(
                new SearchTypeError(Query.builder().id("query-id").build(), "search-type-id", "Search backend failed"));

        final List<ValidationMessage> messages = ValidationErrors.create(exception);

        assertThat(messages).singleElement().satisfies(message -> {
            assertThat(message.validationType()).isEqualTo(ValidationType.QUERY_PARSING_ERROR);
            assertThat(message.errorMessage()).contains("Search backend failed");
        });
    }
}
