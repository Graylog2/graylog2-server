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
package org.graylog2.indexer.ranges;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.eventbus.EventBus;
import org.assertj.jodatime.api.Assertions;
import org.bson.Document;
import org.graylog.testing.mongodb.MongoDBExtension;
import org.graylog.testing.mongodb.MongoDBFixtures;
import org.graylog2.audit.NullAuditEventSender;
import org.graylog2.bindings.providers.MongoJackObjectMapperProvider;
import org.graylog2.database.MongoCollections;
import org.graylog2.database.NotFoundException;
import org.graylog2.indexer.ElasticsearchException;
import org.graylog2.indexer.indexset.registry.IndexSetRegistry;
import org.graylog2.indexer.indices.HealthStatus;
import org.graylog2.indexer.indices.Indices;
import org.graylog2.indexer.indices.events.IndicesClosedEvent;
import org.graylog2.indexer.indices.events.IndicesDeletedEvent;
import org.graylog2.indexer.indices.events.IndicesReopenedEvent;
import org.graylog2.indexer.searches.IndexRangeStats;
import org.graylog2.plugin.system.SimpleNodeId;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.SortedSet;

import static com.mongodb.client.model.Filters.in;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@ExtendWith(MongoDBExtension.class)
@MockitoSettings(strictness = Strictness.WARN)
public class MongoIndexRangeServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapperProvider().get();
    private final MongoJackObjectMapperProvider objectMapperProvider = new MongoJackObjectMapperProvider(objectMapper);

    @Mock
    private Indices indices;
    @Mock
    private IndexSetRegistry indexSetRegistry;
    private EventBus localEventBus;
    private MongoIndexRangeService indexRangeService;
    private MongoCollections mongoCollections;

    @BeforeEach
    public void setUp(MongoCollections mongoCollections) throws Exception {
        this.mongoCollections = mongoCollections;
        localEventBus = new EventBus("local-event-bus");
        indexRangeService = new MongoIndexRangeService(
                mongoCollections, indices, indexSetRegistry,
                new NullAuditEventSender(), new SimpleNodeId("5ca1ab1e-0000-4000-a000-000000000000"), localEventBus);
    }

    @Test
    @MongoDBFixtures("MongoIndexRangeServiceTest.json")
    public void getReturnsExistingIndexRange() throws Exception {
        IndexRange indexRange = indexRangeService.get("graylog_1");

        assertThat(indexRange.indexName()).isEqualTo("graylog_1");
        assertThat(indexRange.begin()).isEqualTo(new DateTime(2015, 1, 1, 0, 0, DateTimeZone.UTC));
        assertThat(indexRange.end()).isEqualTo(new DateTime(2015, 1, 2, 0, 0, DateTimeZone.UTC));
        assertThat(indexRange.calculatedAt()).isEqualTo(new DateTime(2015, 1, 2, 0, 0, DateTimeZone.UTC));
        assertThat(indexRange.calculationDuration()).isEqualTo(23);
    }

    @Test
    @MongoDBFixtures("MongoIndexRangeServiceTest-LegacyIndexRanges.json")
    public void getIgnoresLegacyIndexRange() throws Exception {
        assertThrows(NotFoundException.class, () ->
                indexRangeService.get("graylog_0"));
    }

    @Test
    public void getThrowsNotFoundException() throws Exception {
        assertThrows(NotFoundException.class, () ->
                indexRangeService.get("does-not-exist"));
    }

    /**
     * Test the following constellation:
     * <pre>
     *                        [-        index range       -]
     * [- graylog_1 -][- graylog_2 -][- graylog_3 -][- graylog_4 -][- graylog_5 -]
     * </pre>
     */
    @Test
    @MongoDBFixtures("MongoIndexRangeServiceTest-distinct.json")
    public void findReturnsIndexRangesWithinGivenRange() throws Exception {
        final DateTime begin = new DateTime(2015, 1, 2, 12, 0, DateTimeZone.UTC);
        final DateTime end = new DateTime(2015, 1, 4, 12, 0, DateTimeZone.UTC);
        final SortedSet<IndexRange> indexRanges = indexRangeService.find(begin, end);

        assertThat(indexRanges).containsExactly(
                MongoIndexRange.create("55e0261a0cc6980000000008", "graylog_deflect", new DateTime(1970, 1, 1, 0, 0, DateTimeZone.UTC), new DateTime(1970, 1, 1, 0, 0, DateTimeZone.UTC), new DateTime(2015, 1, 6, 0, 0, DateTimeZone.UTC), 42),
                MongoIndexRange.create("55e0261a0cc6980000000002", "graylog_2", new DateTime(2015, 1, 2, 0, 0, DateTimeZone.UTC), new DateTime(2015, 1, 3, 0, 0, DateTimeZone.UTC), new DateTime(2015, 1, 3, 0, 0, DateTimeZone.UTC), 42),
                MongoIndexRange.create("55e0261a0cc6980000000003", "graylog_3", new DateTime(2015, 1, 3, 0, 0, DateTimeZone.UTC), new DateTime(2015, 1, 4, 0, 0, DateTimeZone.UTC), new DateTime(2015, 1, 4, 0, 0, DateTimeZone.UTC), 42),
                MongoIndexRange.create("55e0261a0cc6980000000004", "graylog_4", new DateTime(2015, 1, 4, 0, 0, DateTimeZone.UTC), new DateTime(2015, 1, 5, 0, 0, DateTimeZone.UTC), new DateTime(2015, 1, 5, 0, 0, DateTimeZone.UTC), 42),
                MongoIndexRange.create("55e0261a0cc6980000000006", "graylog_6", new DateTime(1970, 1, 1, 0, 0, DateTimeZone.UTC), new DateTime(2015, 1, 6, 0, 0, DateTimeZone.UTC), new DateTime(2015, 1, 6, 0, 0, DateTimeZone.UTC), 42)
        );
    }

    @Test
    @MongoDBFixtures("MongoIndexRangeServiceTest-distinct.json")
    public void findReturnsOnlyDeflectorIndex() throws Exception {
        // looking at a timerange that contains no other indices so only the deflector is returned
        final DateTime begin = new DateTime(2017, 1, 1, 0, 0, DateTimeZone.UTC);
        final DateTime end = new DateTime(2017, 11, 1, 0, 0, DateTimeZone.UTC);
        final SortedSet<IndexRange> indexRanges = indexRangeService.find(begin, end);

        assertThat(indexRanges).containsExactly(
                MongoIndexRange.create("55e0261a0cc6980000000008", "graylog_deflect", new DateTime(1970, 1, 1, 0, 0, DateTimeZone.UTC), new DateTime(1970, 1, 1, 0, 0, DateTimeZone.UTC), new DateTime(2015, 1, 6, 0, 0, DateTimeZone.UTC), 42)
        );
    }

    @Test
    @MongoDBFixtures("MongoIndexRangeServiceTest-LegacyIndexRanges.json")
    public void findIgnoresLegacyIndexRanges() throws Exception {
        when(indices.waitForRecovery("graylog_1")).thenReturn(HealthStatus.Green);

        final DateTime begin = new DateTime(2015, 1, 1, 0, 0, DateTimeZone.UTC);
        final DateTime end = new DateTime(2015, 2, 1, 0, 0, DateTimeZone.UTC);
        final SortedSet<IndexRange> indexRanges = indexRangeService.find(begin, end);

        assertThat(indexRanges).containsOnly(
                MongoIndexRange.create("55e0261a0cc6980000000003", "graylog_1", new DateTime(2015, 1, 1, 0, 0, DateTimeZone.UTC), new DateTime(2015, 1, 2, 0, 0, DateTimeZone.UTC), new DateTime(2015, 1, 2, 0, 0, DateTimeZone.UTC), 42)
        );
    }

    @Test
    @MongoDBFixtures("MongoIndexRangeServiceTest.json")
    public void findReturnsNothingBeforeBegin() throws Exception {
        final DateTime begin = new DateTime(2016, 1, 1, 0, 0, DateTimeZone.UTC);
        final DateTime end = new DateTime(2016, 1, 2, 0, 0, DateTimeZone.UTC);
        Set<IndexRange> indexRanges = indexRangeService.find(begin, end);

        assertThat(indexRanges).isEmpty();
    }

    @Test
    @MongoDBFixtures("MongoIndexRangeServiceTest.json")
    public void findAllReturnsAllIndexRanges() throws Exception {
        assertThat(indexRangeService.findAll()).hasSize(2);
    }

    @Test
    @MongoDBFixtures("MongoIndexRangeServiceTest-LegacyIndexRanges.json")
    public void findAllReturnsAllIgnoresLegacyIndexRanges() throws Exception {
        assertThat(indexRangeService.findAll()).hasSize(1);
    }

    @Test
    @MongoDBFixtures("MongoIndexRangeServiceTest.json")
    public void calculateRangeReturnsIndexRange() throws Exception {
        final String index = "graylog";
        final DateTime min = new DateTime(2015, 1, 1, 1, 0, DateTimeZone.UTC);
        final DateTime max = new DateTime(2015, 1, 1, 5, 0, DateTimeZone.UTC);
        when(indices.waitForRecovery(index)).thenReturn(HealthStatus.Green);
        when(indices.indexRangeStatsOfIndex(index)).thenReturn(IndexRangeStats.create(min, max));

        final IndexRange indexRange = indexRangeService.calculateRange(index);

        assertThat(indexRange.indexName()).isEqualTo(index);
        assertThat(indexRange.begin()).isEqualTo(min);
        assertThat(indexRange.end()).isEqualTo(max);
        Assertions.assertThat(indexRange.calculatedAt()).isEqualToIgnoringHours(DateTime.now(DateTimeZone.UTC));
    }

    @Test
    public void calculateRangeFailsIfIndexIsNotHealthy() throws Exception {
        assertThrows(ElasticsearchException.class, () -> {
            final String index = "graylog";
            when(indices.waitForRecovery(index)).thenThrow(new ElasticsearchException("TEST"));

            indexRangeService.calculateRange(index);
        });
    }

    @Test
    @MongoDBFixtures("MongoIndexRangeServiceTest-EmptyCollection.json")
    public void testCalculateRangeWithEmptyIndex() throws Exception {
        final String index = "graylog";
        when(indices.indexRangeStatsOfIndex(index)).thenReturn(IndexRangeStats.EMPTY);
        when(indices.waitForRecovery(index)).thenReturn(HealthStatus.Green);

        final IndexRange range = indexRangeService.calculateRange(index);

        assertThat(range).isNotNull();
        assertThat(range.indexName()).isEqualTo(index);
        assertThat(range.begin()).isEqualTo(new DateTime(0L, DateTimeZone.UTC));
        assertThat(range.end()).isEqualTo(new DateTime(0L, DateTimeZone.UTC));
    }

    @Test
    public void testCalculateRangeWithNonExistingIndex() throws Exception {
        when(indices.waitForRecovery("does-not-exist")).thenReturn(HealthStatus.Red);

        assertThatThrownBy(() -> indexRangeService.calculateRange("does-not-exist"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Unable to calculate range for index <does-not-exist>, index is unhealthy: Red");
    }

    @Test
    void calculateAndSave() {
        final String index = "graylog";
        final DateTime min = new DateTime(2015, 1, 1, 1, 0, DateTimeZone.UTC);
        final DateTime max = new DateTime(2015, 1, 1, 5, 0, DateTimeZone.UTC);
        when(indices.waitForRecovery(index)).thenReturn(HealthStatus.Green);
        when(indices.indexRangeStatsOfIndex(index)).thenReturn(IndexRangeStats.create(min, max));

        indexRangeService.save(indexRangeService.calculateRange(index));

        final var ranges = indexRangeService.findAll();

        assertThat(ranges).hasSize(1);

        final var savedRange = ranges.first();

        assertThat(savedRange.indexName()).isEqualTo(index);
        assertThat(savedRange.begin()).isEqualTo(min);
        assertThat(savedRange.end()).isEqualTo(max);

        when(indices.indexRangeStatsOfIndex(index)).thenReturn(IndexRangeStats.create(min.plusYears(1), max.plusYears(1)));

        assertThat(indexRangeService.calculateRangeAndSave(index)).isTrue();

        final var updatedRanges = indexRangeService.findAll();

        assertThat(updatedRanges).hasSize(1);

        final var updatedRange = updatedRanges.first();

        assertThat(updatedRange.indexName()).isEqualTo(index);
        assertThat(updatedRange.begin()).isEqualTo(min.plusYears(1));
        assertThat(updatedRange.end()).isEqualTo(max.plusYears(1));
    }

    @Test
    public void savePersistsIndexRange() throws Exception {
        final String indexName = "graylog";
        final DateTime begin = new DateTime(2015, 1, 1, 0, 0, DateTimeZone.UTC);
        final DateTime end = new DateTime(2015, 1, 2, 0, 0, DateTimeZone.UTC);
        final DateTime now = DateTime.now(DateTimeZone.UTC);
        final IndexRange indexRange = MongoIndexRange.create(indexName, begin, end, now, 42);

        indexRangeService.save(indexRange);

        final IndexRange result = indexRangeService.get(indexName);
        assertThat(result.indexName()).isEqualTo(indexName);
        assertThat(result.begin()).isEqualTo(begin);
        assertThat(result.end()).isEqualTo(end);
        assertThat(result.calculatedAt()).isEqualTo(now);
        assertThat(result.calculationDuration()).isEqualTo(42);
    }

    @Test
    public void saveOverwritesExistingIndexRange() throws Exception {
        final String indexName = "graylog";
        final DateTime begin = new DateTime(2015, 1, 1, 0, 0, DateTimeZone.UTC);
        final DateTime end = new DateTime(2015, 1, 2, 0, 0, DateTimeZone.UTC);
        final DateTime now = DateTime.now(DateTimeZone.UTC);
        final IndexRange indexRangeBefore = MongoIndexRange.create(indexName, begin, end, now, 1);
        final IndexRange indexRangeAfter = MongoIndexRange.create(indexName, begin, end, now, 2);

        indexRangeService.save(indexRangeBefore);

        final IndexRange before = indexRangeService.get(indexName);
        assertThat(before.calculationDuration()).isEqualTo(1);

        indexRangeService.save(indexRangeAfter);

        final IndexRange after = indexRangeService.get(indexName);
        assertThat(after.calculationDuration()).isEqualTo(2);
    }

    @Test
    @MongoDBFixtures("MongoIndexRangeServiceTest.json")
    public void remove() throws Exception {
        assertThat(indexRangeService.findAll()).hasSize(2);

        assertThat(indexRangeService.remove("graylog_1")).isTrue();
        assertThat(indexRangeService.remove("graylog_1")).isFalse();

        assertThat(indexRangeService.findAll()).hasSize(1);
    }

    @Test
    @MongoDBFixtures("MongoIndexRangeServiceTest.json")
    public void testHandleIndexDeletion() throws Exception {
        assertThat(indexRangeService.findAll()).hasSize(2);

        localEventBus.post(IndicesDeletedEvent.create(Collections.singleton("graylog_1")));

        assertThat(indexRangeService.findAll()).hasSize(1);
    }

    @Test
    @MongoDBFixtures("MongoIndexRangeServiceTest.json")
    public void testHandleIndexClosing() throws Exception {
        when(indexSetRegistry.isManagedIndex("graylog_1")).thenReturn(true);

        assertThat(indexRangeService.findAll()).hasSize(2);

        localEventBus.post(IndicesClosedEvent.create(Collections.singleton("graylog_1")));

        assertThat(indexRangeService.findAll()).hasSize(1);
    }

    @Test
    @MongoDBFixtures("MongoIndexRangeServiceTest.json")
    public void testHandleIndexReopening() throws Exception {
        final DateTime begin = new DateTime(2016, 1, 1, 0, 0, DateTimeZone.UTC);
        final DateTime end = new DateTime(2016, 1, 15, 0, 0, DateTimeZone.UTC);
        when(indices.indexRangeStatsOfIndex("graylog_3")).thenReturn(IndexRangeStats.create(begin, end));
        when(indexSetRegistry.isManagedIndex("graylog_3")).thenReturn(true);
        when(indices.waitForRecovery("graylog_3")).thenReturn(HealthStatus.Green);

        localEventBus.post(IndicesReopenedEvent.create(Collections.singleton("graylog_3")));

        final SortedSet<IndexRange> indexRanges = indexRangeService.find(begin, end);
        assertThat(indexRanges).hasSize(1);
        assertThat(indexRanges.first().indexName()).isEqualTo("graylog_3");
        assertThat(indexRanges.first().begin()).isEqualTo(begin);
        assertThat(indexRanges.first().end()).isEqualTo(end);
    }

    @Test
    @MongoDBFixtures("MongoIndexRangeServiceTest.json")
    public void testHandleIndexReopeningWhenNotManaged() throws Exception {
        final DateTime begin = new DateTime(2016, 1, 1, 0, 0, DateTimeZone.UTC);
        final DateTime end = new DateTime(2016, 1, 15, 0, 0, DateTimeZone.UTC);
        when(indexSetRegistry.isManagedIndex("graylog_3")).thenReturn(false);
        when(indices.indexRangeStatsOfIndex("graylog_3")).thenReturn(IndexRangeStats.EMPTY);

        localEventBus.post(IndicesReopenedEvent.create(Collections.singleton("graylog_3")));

        final SortedSet<IndexRange> indexRanges = indexRangeService.find(begin, end);
        assertThat(indexRanges).isEmpty();
    }

    @Test
    @MongoDBFixtures("MongoIndexRangeServiceTest.json")
    public void testIndexRename() {
        assertThat(indexRangeService.renameIndex("graylog_2", "graylog_warm_2")).isTrue();

        final SortedSet<IndexRange> indexRange = indexRangeService.findAll();
        assertThat(indexRange).satisfies(r -> {
            assertThat(r.stream().anyMatch(s -> s.indexName().equals("graylog_1"))).isTrue();
            assertThat(r.stream().anyMatch(s -> s.indexName().equals("graylog_2"))).isFalse();
            assertThat(r.stream().anyMatch(s -> s.indexName().equals("graylog_warm_2"))).isTrue();
        });
    }

    @Test
    public void findOldestReturnsTheMatchingRangeWithTheLowestBegin() {
        saveRange("graylog_3", day(3), List.of("s-1"));
        saveRange("graylog_2", day(2), List.of("s-2"));
        saveRange("graylog_1", day(1), List.of("s-1"));

        assertThat(indexRangeService.findOldest(in(IndexRange.FIELD_STREAM_IDS, Set.of("s-1")), range -> true))
                .hasValueSatisfying(range -> assertThat(range.indexName()).isEqualTo("graylog_1"));
    }

    @Test
    public void findOldestSkipsRangesTheFilterRejects() {
        saveRange("graylog_1", day(1), List.of("s-1"));
        saveRange("graylog_3", day(3), List.of("s-1"));

        assertThat(indexRangeService.findOldest(in(IndexRange.FIELD_STREAM_IDS, Set.of("s-1")),
                range -> !range.indexName().equals("graylog_1")))
                .hasValueSatisfying(range -> assertThat(range.indexName()).isEqualTo("graylog_3"));
    }

    @Test
    public void findOldestLeavesOutUnknownRanges() {
        indexRangeService.save(MongoIndexRange.create("graylog_9", new DateTime(0L, DateTimeZone.UTC),
                new DateTime(0L, DateTimeZone.UTC), day(9), 0, List.of("s-1")));

        assertThat(indexRangeService.findOldest(in(IndexRange.FIELD_STREAM_IDS, Set.of("s-1")), range -> true)).isEmpty();

        saveRange("graylog_5", day(5), List.of("s-1"));
        assertThat(indexRangeService.findOldest(in(IndexRange.FIELD_STREAM_IDS, Set.of("s-1")), range -> true))
                .hasValueSatisfying(range -> assertThat(range.indexName()).isEqualTo("graylog_5"));
    }

    @Test
    public void findOldestKeepsRangesThatBeginAtZeroButEndLater() {
        indexRangeService.save(MongoIndexRange.create("graylog_0", new DateTime(0L, DateTimeZone.UTC), day(1), day(1), 0, List.of("s-1")));
        saveRange("graylog_2", day(2), List.of("s-1"));

        assertThat(indexRangeService.findOldest(in(IndexRange.FIELD_STREAM_IDS, Set.of("s-1")), range -> true))
                .hasValueSatisfying(range -> assertThat(range.indexName()).isEqualTo("graylog_0"));
    }

    @Test
    public void findOldestLeavesOutLegacyRanges() {
        mongoCollections.nonEntityCollection("index_ranges", Document.class).insertOne(new Document("index_name", "graylog_0")
                .append("start", day(0).getMillis())
                .append("begin", day(0).getMillis())
                .append("end", day(1).getMillis())
                .append("stream_ids", List.of("s-1")));
        saveRange("graylog_2", day(2), List.of("s-1"));

        assertThat(indexRangeService.findOldest(in(IndexRange.FIELD_STREAM_IDS, Set.of("s-1")), range -> true))
                .hasValueSatisfying(range -> assertThat(range.indexName()).isEqualTo("graylog_2"));
    }

    private void saveRange(String index, DateTime begin, List<String> streamIds) {
        indexRangeService.save(MongoIndexRange.create(index, begin, begin.plusDays(1), begin.plusDays(1), 0, streamIds));
    }

    private static DateTime day(int day) {
        return new DateTime(2015, 1, 1, 0, 0, DateTimeZone.UTC).plusDays(day);
    }
}
