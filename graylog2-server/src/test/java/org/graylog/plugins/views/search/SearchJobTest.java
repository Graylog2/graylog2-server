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
package org.graylog.plugins.views.search;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class SearchJobTest {
    private final SearchJob searchJob = new SearchJob("job", mock(Search.class), "user", "node");

    private static CompletableFuture<QueryResult> done(QueryResult.State state) {
        return CompletableFuture.completedFuture(QueryResult.emptyResult().toBuilder().state(state).build());
    }

    @Test
    void resultsContainOnlyFinishedQueries() {
        final QueryResult completed = QueryResult.emptyResult();
        final QueryResult failed = QueryResult.emptyResult().toBuilder().state(QueryResult.State.FAILED).build();
        searchJob.addQueryResultFuture("completed", CompletableFuture.completedFuture(completed));
        searchJob.addQueryResultFuture("failed", CompletableFuture.completedFuture(failed));
        searchJob.addQueryResultFuture("incomplete", done(QueryResult.State.INCOMPLETE));
        searchJob.addQueryResultFuture("running", new CompletableFuture<>());

        assertThat(searchJob.results())
                .containsOnlyKeys("completed", "failed")
                .containsEntry("completed", completed)
                .containsEntry("failed", failed);
    }

    @Test
    void resultsSkipTheRootQuery() {
        searchJob.addQueryResultFuture("", done(QueryResult.State.COMPLETED));
        searchJob.addQueryResultFuture("query", done(QueryResult.State.COMPLETED));

        assertThat(searchJob.results()).containsOnlyKeys("query");
    }
}
