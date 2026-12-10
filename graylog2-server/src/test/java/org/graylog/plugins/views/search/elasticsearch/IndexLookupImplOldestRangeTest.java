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
package org.graylog.plugins.views.search.elasticsearch;

import com.google.common.eventbus.EventBus;
import org.graylog.plugins.views.search.IndexRangeContainsOneOfStreams;
import org.graylog.testing.mongodb.MongoDBExtension;
import org.graylog2.audit.NullAuditEventSender;
import org.graylog2.database.MongoCollections;
import org.graylog2.indexer.indexset.IndexSet;
import org.graylog2.indexer.indexset.registry.IndexSetRegistry;
import org.graylog2.indexer.indices.Indices;
import org.graylog2.indexer.ranges.IndexRange;
import org.graylog2.indexer.ranges.MongoIndexRange;
import org.graylog2.indexer.ranges.MongoIndexRangeService;
import org.graylog2.plugin.streams.Stream;
import org.graylog2.plugin.system.SimpleNodeId;
import org.graylog2.streams.StreamService;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Runs the lookup of the oldest index range against MongoDB, so the query it builds is tested, not a copy of it.
 */
@ExtendWith(MongoDBExtension.class)
class IndexLookupImplOldestRangeTest {
    private static final DateTime START = new DateTime(2015, 1, 1, 0, 0, DateTimeZone.UTC);

    private final StreamService streamService = mock(StreamService.class);
    private MongoIndexRangeService indexRangeService;
    private IndexLookup indexLookup;

    @BeforeEach
    void setUp(MongoCollections mongoCollections) {
        indexRangeService = new MongoIndexRangeService(mongoCollections, mock(Indices.class), mock(IndexSetRegistry.class),
                new NullAuditEventSender(), new SimpleNodeId("5ca1ab1e-0000-4000-a000-000000000000"), new EventBus());
        indexLookup = new IndexLookupImpl(indexRangeService, streamService);

        final IndexSet indexSet = mock(IndexSet.class);
        when(indexSet.isManagedIndex("mine_0")).thenReturn(true);
        final Stream stream = mock(Stream.class);
        when(stream.getId()).thenReturn("s-1");
        when(stream.getIndexSet()).thenReturn(indexSet);
        when(streamService.loadByIds(Set.of("s-1"))).thenReturn(Set.of(stream));
    }

    @Test
    void findsTheOldestRangeOfTheStream() {
        saveRange("other_0", 0, List.of("s-2"));
        saveRange("mine_2", 2, List.of("s-1", "s-2"));
        saveRange("mine_1", 1, List.of("s-1"));
        saveRange("unknown", -1, List.of("s-1"));

        assertThat(indexLookup.oldestIndexRangeForStreams(Set.of("s-1")).map(IndexRange::indexName)).contains("mine_1");
    }

    @Test
    void countsRangesWithoutStreamIdsOnlyForTheStreamsIndexSet() {
        saveRange("foreign_0", 0, null);
        saveRange("mine_0", 1, null);
        saveRange("mine_2", 2, List.of("s-1"));

        assertThat(indexLookup.oldestIndexRangeForStreams(Set.of("s-1")).map(IndexRange::indexName)).contains("mine_0");
    }

    @Test
    void doesNotQueryRangesOfDeletedStreams() {
        final Stream stream = streamService.loadByIds(Set.of("s-1")).iterator().next();
        when(streamService.loadByIds(Set.of("s-1", "deleted"))).thenReturn(Set.of(stream));
        final IndexRangeContainsOneOfStreams filter = spy(new IndexRangeContainsOneOfStreams());
        final IndexLookup lookup = new IndexLookupImpl(indexRangeService, streamService, filter);
        saveRange("deleted_0", 0, List.of("deleted"));
        saveRange("mine_1", 1, List.of("s-1"));

        assertThat(lookup.oldestIndexRangeForStreams(Set.of("s-1", "deleted")).map(IndexRange::indexName)).contains("mine_1");
        verify(filter, never()).test(argThat(range -> range.indexName().equals("deleted_0")), any());
    }

    @Test
    void findsNothingForDeletedStreams() {
        saveRange("mine_1", 1, List.of("deleted"));

        assertThat(indexLookup.oldestIndexRangeForStreams(Set.of("deleted"))).isEmpty();
    }

    // A day of -1 saves the range of 0 to 0 that an index has until its range is known.
    private void saveRange(String index, int day, List<String> streamIds) {
        final DateTime begin = day < 0 ? new DateTime(0L, DateTimeZone.UTC) : START.plusDays(day);
        final DateTime end = day < 0 ? begin : begin.plusDays(1);
        indexRangeService.save(MongoIndexRange.create(index, begin, end, START, 0, streamIds));
    }
}
