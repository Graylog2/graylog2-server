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

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.graylog.plugins.views.search.Query;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import static org.apache.commons.lang3.StringUtils.isBlank;
import static org.graylog2.shared.utilities.ExceptionUtils.getRootCause;
import static org.graylog2.shared.utilities.ExceptionUtils.getRootCauseMessage;

public class QueryError implements SearchError {

    private final Query query;

    @Nullable
    private final Throwable throwable;

    private final String description;

    private final boolean fatal;

    public QueryError(@Nonnull Query query, Throwable throwable) {
        this(query, throwable, describe(throwable), false);
    }

    public QueryError(@Nonnull Query query, String description) {
        this(query, null, description, false);
    }

    public QueryError(@Nonnull Query query, String description, boolean fatal) {
        this(query, null, description, fatal);
    }

    public QueryError(Query query, @Nullable Throwable throwable, String description, boolean fatal) {
        this.query = query;
        this.throwable = throwable;
        this.description = description;
        this.fatal = fatal;
    }

    @JsonProperty("query_id")
    public String queryId() {
        return query.id();
    }

    @Override
    public String description() {
        return description;
    }

    @Nullable
    @JsonIgnore
    public Throwable throwable() {
        return throwable;
    }

    // Stack traces belong in the server log, not in the search API response.
    @Nullable
    @JsonIgnore
    public String backtrace() {
        if (throwable == null) {
            return null;
        }
        return ExceptionUtils.getStackTrace(throwable);
    }

    @Override
    public boolean fatal() {
        return fatal;
    }

    private static String describe(Throwable throwable) {
        final Throwable rootCause = getRootCause(throwable);
        if (rootCause != null && isBlank(rootCause.getMessage())) {
            return rootCause.getClass().getName();
        }
        return getRootCauseMessage(throwable);
    }
}
