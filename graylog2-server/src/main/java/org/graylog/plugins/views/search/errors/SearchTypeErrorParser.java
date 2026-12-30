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

import org.apache.commons.lang3.exception.ExceptionUtils;
import org.graylog.plugins.views.search.Query;
import org.graylog2.indexer.ElasticsearchException;

import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class SearchTypeErrorParser {

    private static final int MAX_DEPTH_OF_EXCEPTION_CAUSE_ANALYSIS = 10;

    // Search backend exception types caused by the request. Any other type is treated as a server problem.
    private static final Set<String> CLIENT_ERROR_TYPES = Set.of(
            "query_shard_exception", "parse_exception", "parsing_exception", "search_parse_exception");
    // Only wraps the failures of the single shards, which are checked on their own.
    private static final String SHARD_FAILURES_WRAPPER_TYPE = "search_phase_execution_exception";
    // "[type=..., reason=...]" from OpenSearch 2, Elasticsearch 7 and shard failures, "returned error: ... - " from OpenSearch 3.
    private static final Pattern EXCEPTION_TYPE = Pattern.compile("\\[type=([a-z_]+), reason=|^Search type returned error: ([a-z_]+) - ");

    public static SearchTypeError parse(Query query, String searchTypeId, ElasticsearchException ex) {

        if (isSearchTypeAbortedError(ex)) {
            return new SearchTypeAbortedError(query, searchTypeId, ex);
        }

        Throwable possibleResultWindowException = ex;
        int attempt = 0;
        while (possibleResultWindowException != null && attempt < MAX_DEPTH_OF_EXCEPTION_CAUSE_ANALYSIS) {
            final Integer resultWindowLimit = parseResultLimit(possibleResultWindowException);
            if (resultWindowLimit != null) {
                return new ResultWindowLimitError(query, searchTypeId, resultWindowLimit);
            }
            possibleResultWindowException = possibleResultWindowException.getCause();
            attempt++;
        }

        return new SearchTypeError(query, searchTypeId, ex, isClientError(ex));
    }

    private static boolean isClientError(Throwable ex) {
        final Set<String> types = ExceptionUtils.getThrowableList(ex).stream()
                .map(Throwable::getMessage)
                .filter(Objects::nonNull)
                .flatMap(message -> EXCEPTION_TYPE.matcher(message).results())
                .map(match -> match.group(1) != null ? match.group(1) : match.group(2))
                .filter(type -> !SHARD_FAILURES_WRAPPER_TYPE.equals(type))
                .collect(Collectors.toSet());
        return !types.isEmpty() && CLIENT_ERROR_TYPES.containsAll(types);
    }

    public static Integer getResultWindowLimitFromError(final Throwable ex) {
        Throwable possibleResultWindowException = ex;
        int attempt = 0;
        while (possibleResultWindowException != null && attempt < MAX_DEPTH_OF_EXCEPTION_CAUSE_ANALYSIS) {
            final Integer resultWindowLimit = parseResultLimit(possibleResultWindowException);
            if (resultWindowLimit != null) {
                return resultWindowLimit;
            }
            possibleResultWindowException = possibleResultWindowException.getCause();
            attempt++;
        }

        return null;
    }

    private static boolean isSearchTypeAbortedError(ElasticsearchException ex) {
        return ex != null &&
                (
                        ex.getMessage().contains("type=task_cancelled_exception")
                                || (ex.getCause() != null && ex.getCause() instanceof TimeoutException)
                );

    }

    private static Integer parseResultLimit(Throwable throwable) {
        return parseResultLimit(throwable.getMessage());
    }

    public static Integer parseResultLimit(String description) {
        if (description.toLowerCase(Locale.US).contains("result window is too large")) {
            final Matcher matcher = Pattern.compile("[0-9]+").matcher(description);
            if (matcher.find()) {
                return Integer.parseInt(matcher.group(0));
            }
        }
        return null;
    }

}
