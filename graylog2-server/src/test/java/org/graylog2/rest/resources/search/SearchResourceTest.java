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
package org.graylog2.rest.resources.search;

import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.WebApplicationException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.graylog.plugins.views.search.Query;
import org.graylog.plugins.views.search.QueryResult;
import org.graylog.plugins.views.search.SearchJob;
import org.graylog.plugins.views.search.engine.SearchExecutor;
import org.graylog.plugins.views.search.errors.QueryError;
import org.graylog.plugins.views.search.errors.SearchError;
import org.graylog.plugins.views.search.errors.SearchTypeErrorParser;
import org.graylog2.decorators.DecoratorProcessor;
import org.graylog2.indexer.ElasticsearchException;
import org.graylog2.indexer.searches.Searches;
import org.graylog2.indexer.searches.SearchesClusterConfig;
import org.graylog2.plugin.cluster.ClusterConfigService;
import org.graylog2.plugin.indexer.searches.timeranges.AbsoluteRange;
import org.graylog2.plugin.indexer.searches.timeranges.TimeRange;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.joda.time.Period;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.net.ConnectException;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.WARN)
public class SearchResourceTest {
    private static final Query QUERY = Query.builder().id("query-id").build();

    @Mock
    private Searches searches;

    @Mock
    private ClusterConfigService clusterConfigService;

    @Mock
    private DecoratorProcessor decoratorProcessor;

    @Mock
    private SearchExecutor searchExecutor;

    private SearchResource searchResource;
    private Period queryLimitPeriod;

    @BeforeEach
    public void setUp() {
        queryLimitPeriod = Period.parse("P1D");
        searchResource = new SearchResource(searches, clusterConfigService, decoratorProcessor, searchExecutor) {
        };

        when(clusterConfigService.get(SearchesClusterConfig.class)).thenReturn(SearchesClusterConfig.createDefault()
                .toBuilder()
                .queryTimeRangeLimit(queryLimitPeriod)
                .build());
    }

    @Test
    public void restrictTimeRangeReturnsGivenTimeRangeWithinLimit() {
        when(clusterConfigService.get(SearchesClusterConfig.class)).thenReturn(SearchesClusterConfig.createDefault()
                .toBuilder()
                .queryTimeRangeLimit(queryLimitPeriod)
                .build());

        final DateTime from = new DateTime(2015, 1, 15, 12, 0, DateTimeZone.UTC);
        final DateTime to = from.plusHours(1);
        final TimeRange timeRange = AbsoluteRange.create(from, to);

        final TimeRange restrictedTimeRange = searchResource.restrictTimeRange(timeRange);
        assertThat(restrictedTimeRange).isNotNull();
        assertThat(restrictedTimeRange.getFrom()).isEqualTo(from);
        assertThat(restrictedTimeRange.getTo()).isEqualTo(to);
    }

    @Test
    public void restrictTimeRangeReturnsGivenTimeRangeIfNoLimitHasBeenSet() {
        when(clusterConfigService.get(SearchesClusterConfig.class)).thenReturn(SearchesClusterConfig.createDefault()
                .toBuilder()
                .queryTimeRangeLimit(Period.ZERO)
                .build());

        final SearchResource resource = new SearchResource(searches, clusterConfigService, decoratorProcessor, searchExecutor) {
        };

        final DateTime from = new DateTime(2015, 1, 15, 12, 0, DateTimeZone.UTC);
        final DateTime to = from.plusYears(1);
        final TimeRange timeRange = AbsoluteRange.create(from, to);

        final TimeRange restrictedTimeRange = resource.restrictTimeRange(timeRange);
        assertThat(restrictedTimeRange).isNotNull();
        assertThat(restrictedTimeRange.getFrom()).isEqualTo(from);
        assertThat(restrictedTimeRange.getTo()).isEqualTo(to);
    }

    @Test
    public void restrictTimeRangeReturnsLimitedTimeRange() {
        when(clusterConfigService.get(SearchesClusterConfig.class)).thenReturn(SearchesClusterConfig.createDefault()
                .toBuilder()
                .queryTimeRangeLimit(queryLimitPeriod)
                .build());

        final DateTime from = new DateTime(2015, 1, 15, 12, 0, DateTimeZone.UTC);
        final DateTime to = from.plus(queryLimitPeriod.multipliedBy(2));
        final TimeRange timeRange = AbsoluteRange.create(from, to);
        final TimeRange restrictedTimeRange = searchResource.restrictTimeRange(timeRange);

        assertThat(restrictedTimeRange).isNotNull();
        assertThat(restrictedTimeRange.getFrom()).isEqualTo(to.minus(queryLimitPeriod));
        assertThat(restrictedTimeRange.getTo()).isEqualTo(to);
    }

    @Test
    public void invalidQueryReturnsBadRequestWithReason() {
        final SearchError error = searchTypeError("Search type returned error: parse_exception - parse_exception: '*' or '?' not allowed as first character in WildcardQuery");

        assertThatThrownBy(() -> extractSearchResponse(error))
                .isInstanceOfSatisfying(BadRequestException.class, e -> assertThat(e.getResponse().getStatus()).isEqualTo(400))
                .hasMessage("Failed to obtain results: Search type returned error: parse_exception - parse_exception: '*' or '?' not allowed as first character in WildcardQuery.");
    }

    @Test
    public void resultWindowTooLargeReturnsBadRequest() {
        final SearchError error = searchTypeError("Result window is too large, [from + size] must be less than or equal to: [10000]");

        assertThatThrownBy(() -> extractSearchResponse(error))
                .isInstanceOf(BadRequestException.class)
                .hasMessageStartingWith("Failed to obtain results: Result window is too large");
    }

    @Test
    public void overloadedSearchBackendStaysServerError() {
        final SearchError error = searchTypeError("Search type returned error: es_rejected_execution_exception - rejected execution of search");

        assertServerError(() -> extractSearchResponse(error));
    }

    @Test
    public void unreachableSearchBackendStaysServerError() {
        final SearchError error = new QueryError(QUERY, new ConnectException("Connection refused"));

        assertServerError(() -> extractSearchResponse(error));
    }

    @Test
    public void invalidQueryTogetherWithBackendFailureStaysServerError() {
        final SearchError invalidQuery = searchTypeError("Search type returned error: query_shard_exception - Failed to parse query [foo:(]");
        final SearchError backendFailure = searchTypeError("Search type returned error: es_rejected_execution_exception - rejected execution of search");

        assertServerError(() -> extractSearchResponse(invalidQuery, backendFailure));
    }

    private static SearchError searchTypeError(String message) {
        return SearchTypeErrorParser.parse(QUERY, "search-type-id", new ElasticsearchException(message));
    }

    private void extractSearchResponse(SearchError... errors) {
        final SearchJob searchJob = mock(SearchJob.class);
        when(searchJob.results()).thenReturn(Map.of(QUERY.id(),
                QueryResult.builder().query(QUERY).searchTypes(Map.of()).errors(Set.of(errors)).build()));

        searchResource.extractSearchResponse(searchJob, "*", false, null, null, Optional.empty());
    }

    // A RuntimeException that is no WebApplicationException is answered with a 500 by AnyExceptionClassMapper, which logs it.
    private static void assertServerError(ThrowingCallable callable) {
        assertThatThrownBy(callable)
                .isInstanceOf(RuntimeException.class)
                .isNotInstanceOf(WebApplicationException.class)
                .hasMessageStartingWith("Failed to obtain results: ");
    }
}
