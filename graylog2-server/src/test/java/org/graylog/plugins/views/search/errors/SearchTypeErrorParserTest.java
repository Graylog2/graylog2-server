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

import org.graylog.plugins.views.search.Query;
import org.graylog.plugins.views.search.elasticsearch.ElasticsearchQueryString;
import org.graylog.plugins.views.search.engine.EmptyTimeRange;
import org.graylog2.indexer.ElasticsearchException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;


class SearchTypeErrorParserTest {

    private Query query;

    @BeforeEach
    void setUp() {
        query = Query.builder()
                .id("test_query")
                .timerange(EmptyTimeRange.emptyTimeRange())
                .query(ElasticsearchQueryString.empty())
                .filter(null)
                .build();
    }

    @Test
    void returnsResultWindowLimitError() {
        final ElasticsearchException elasticsearchException = new ElasticsearchException("Result window is too large, [from + size] must be less than or equal to: [42]");
        final SearchTypeError error = SearchTypeErrorParser.parse(query, "searchTypeId", elasticsearchException);

        assertThat(error).isInstanceOf(ResultWindowLimitError.class);

        assertThat((ResultWindowLimitError) error)
                .satisfies(e -> assertEquals(42, e.getResultWindowLimit()))
                .satisfies(e -> assertEquals("searchTypeId", e.searchTypeId()))
                .satisfies(e -> assertEquals("test_query", e.queryId()));
    }

    @Test
    void returnsResultWindowLimitErrorIfPresentInTheExceptionsCauseChain() {
        final ElasticsearchException elasticsearchException = new ElasticsearchException(
                "Something is wrong!",
                new IllegalStateException(
                        "Run for your lives!!!",
                        new ElasticsearchException("Result window is too large, [from + size] must be less than or equal to: [42]")
                ));
        final SearchTypeError error = SearchTypeErrorParser.parse(query, "searchTypeId", elasticsearchException);

        assertThat(error).isInstanceOf(ResultWindowLimitError.class);

        assertThat((ResultWindowLimitError) error)
                .satisfies(e -> assertEquals(42, e.getResultWindowLimit()))
                .satisfies(e -> assertEquals("searchTypeId", e.searchTypeId()))
                .satisfies(e -> assertEquals("test_query", e.queryId()));
    }

    @Test
    void returnsSearchTypeErrorIfNoResultWindowLimitErrorPresent() {
        final ElasticsearchException elasticsearchException = new ElasticsearchException(
                "Something is wrong!",
                new IllegalStateException(
                        "Oh my!!!",
                        new ElasticsearchException("Your Elasticsearch is on a sick leave. If you want your data, ask Opensearch instead.")
                ));
        final SearchTypeError error = SearchTypeErrorParser.parse(query, "searchTypeId", elasticsearchException);

        assertThat(error)
                .satisfies(e -> assertEquals("searchTypeId", e.searchTypeId()))
                .satisfies(e -> assertEquals("test_query", e.queryId()));
        assertThat(error.clientError()).isFalse();
    }

    @Test
    void resultWindowLimitErrorIsClientError() {
        final SearchTypeError error = SearchTypeErrorParser.parse(query, "searchTypeId",
                new ElasticsearchException("Result window is too large, [from + size] must be less than or equal to: [42]"));

        assertThat(error.clientError()).isTrue();
    }

    @Test
    void invalidQueryFromOpenSearch2OrElasticsearch7IsClientError() {
        // OpenSearch 2 and Elasticsearch 7 wrap the parsed failure of the multi-search item, with its causes.
        final ElasticsearchException exception = new ElasticsearchException("Search type returned error: ",
                new RuntimeException("OpenSearch exception [type=search_phase_execution_exception, reason=all shards failed]",
                        new RuntimeException("OpenSearch exception [type=query_shard_exception, reason=Failed to parse query [foo:(]]",
                                new RuntimeException("Elasticsearch exception [type=parse_exception, reason=Cannot parse 'foo:(']"))));

        assertThat(SearchTypeErrorParser.parse(query, "searchTypeId", exception).clientError()).isTrue();
    }

    @Test
    void invalidQueryFromOpenSearch3IsClientError() {
        final ElasticsearchException exception = new ElasticsearchException(
                "Search type returned error: parse_exception - parse_exception: '*' or '?' not allowed as first character in WildcardQuery");

        assertThat(SearchTypeErrorParser.parse(query, "searchTypeId", exception).clientError()).isTrue();
    }

    @Test
    void invalidQueryInShardFailuresIsClientError() {
        final ElasticsearchException exception = new ElasticsearchException("Unable to perform search query: ",
                List.of("OpenSearch exception [type=query_shard_exception, reason=Failed to parse query [foo:(]]."));

        assertThat(SearchTypeErrorParser.parse(query, "searchTypeId", exception).clientError()).isTrue();
    }

    @Test
    void overloadedSearchBackendIsNoClientError() {
        final ElasticsearchException os2 = new ElasticsearchException("Search type returned error: ",
                new RuntimeException("OpenSearch exception [type=es_rejected_execution_exception, reason=rejected execution of search]"));
        final ElasticsearchException os3 = new ElasticsearchException(
                "Search type returned error: circuit_breaking_exception - [parent] Data too large");

        assertThat(SearchTypeErrorParser.parse(query, "searchTypeId", os2).clientError()).isFalse();
        assertThat(SearchTypeErrorParser.parse(query, "searchTypeId", os3).clientError()).isFalse();
    }

    @Test
    void invalidQueryTogetherWithServerFailureInShardFailuresIsNoClientError() {
        final ElasticsearchException exception = new ElasticsearchException("Unable to perform search query: ", List.of(
                "OpenSearch exception [type=query_shard_exception, reason=Failed to parse query [foo:(]].",
                "OpenSearch exception [type=es_rejected_execution_exception, reason=rejected execution of search]."));

        assertThat(SearchTypeErrorParser.parse(query, "searchTypeId", exception).clientError()).isFalse();
    }

    @Test
    void shardFailuresWrapperAloneIsNoClientError() {
        final ElasticsearchException exception = new ElasticsearchException("Search type returned error: ",
                new RuntimeException("OpenSearch exception [type=search_phase_execution_exception, reason=all shards failed]"));

        assertThat(SearchTypeErrorParser.parse(query, "searchTypeId", exception).clientError()).isFalse();
    }
}
