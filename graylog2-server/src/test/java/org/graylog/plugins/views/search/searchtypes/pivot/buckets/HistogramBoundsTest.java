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
package org.graylog.plugins.views.search.searchtypes.pivot.buckets;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.graylog.plugins.views.search.Query;
import org.graylog.plugins.views.search.searchtypes.pivot.BucketSpec;
import org.graylog.plugins.views.search.searchtypes.pivot.Pivot;
import org.graylog.plugins.views.search.searchtypes.pivot.series.Count;
import org.graylog2.plugin.Tools;
import org.graylog2.plugin.indexer.searches.timeranges.AbsoluteRange;
import org.graylog2.plugin.indexer.searches.timeranges.RelativeRange;
import org.graylog2.plugin.indexer.searches.timeranges.TimeRange;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class HistogramBoundsTest {
    private static final DateTime FROM = new DateTime(2026, 9, 1, 0, 0, DateTimeZone.UTC);
    private static final TimeRange ONE_WEEK = AbsoluteRange.create(FROM, FROM.plusDays(7));

    @Test
    void coversTheTimeRangeWithoutItsExclusiveEnd() {
        assertThat(bounds(ONE_WEEK, time("1h")))
                .contains(new HistogramBounds(FROM, FROM.plusDays(7).minusMillis(1)));
    }

    @Test
    void usesTheTimeRangeOfThePivotIfPresent() {
        final Time time = time("1h");
        final Pivot pivot = pivot(List.of(time), List.of()).toBuilder()
                .timerange(AbsoluteRange.create(FROM, FROM.plusDays(1)))
                .build();

        assertThat(HistogramBounds.create(query(ONE_WEEK), pivot, time))
                .contains(new HistogramBounds(FROM, FROM.plusDays(1).minusMillis(1)));
    }

    @Test
    void doesNotCoverTheFuture() {
        final DateTime now = Tools.nowUTC();

        assertThat(bounds(AbsoluteRange.create(now.minusDays(1), now.plusDays(1)), time("1h")))
                .hasValueSatisfying(bounds -> assertThat(bounds.max()).isBetween(now.minusMillis(1), Tools.nowUTC()));
        assertThat(bounds(AbsoluteRange.create(now.plusDays(1), now.plusDays(2)), time("1h"))).isEmpty();
    }

    @Test
    void isEmptyIfNotApplicable() {
        assertThat(bounds(ONE_WEEK, time("1h").toBuilder().extendToTimeRange(false).build())).isEmpty();
        assertThat(bounds(ONE_WEEK, time("1h").toBuilder().field("other_date").build())).isEmpty();
        assertThat(bounds(RelativeRange.allTime(), time("1M"))).isEmpty();
    }

    @Test
    void isEmptyIfThereWouldBeTooManyBuckets() {
        // 604,801 buckets
        assertThat(bounds(ONE_WEEK, time("1s"))).isEmpty();

        // 100 * 169 and 200 * 169 buckets
        final Time time = time("1h");
        assertThat(HistogramBounds.create(query(ONE_WEEK), pivot(List.of(values(100)), List.of(time)), time)).isPresent();
        assertThat(HistogramBounds.create(query(ONE_WEEK), pivot(List.of(values(200)), List.of(time)), time)).isEmpty();
        // Buckets without messages do not have columns.
        assertThat(HistogramBounds.create(query(ONE_WEEK), pivot(List.of(time), List.of(values(200))), time)).isPresent();
    }

    @Test
    void supportsAllAutoIntervals() {
        for (final int seconds : List.of(1, 60, 3600, 86400, 86400 * 30, 86400 * 300, 86400 * 1000)) {
            final TimeRange range = AbsoluteRange.create(FROM.minusSeconds(seconds), FROM);

            assertThat(bounds(range, Time.builder().field("timestamp").interval(AutoInterval.create()).extendToTimeRange(true).build()))
                    .isPresent();
        }
    }

    @Test
    void optionIsOnlySerializedIfEnabled() throws Exception {
        final ObjectMapper objectMapper = new ObjectMapperProvider().get();
        objectMapper.registerSubtypes(Time.class, TimeUnitInterval.class);
        final Time enabled = time("1h");
        final Time disabled = enabled.toBuilder().extendToTimeRange(false).build();

        assertThat(objectMapper.writeValueAsString(enabled)).contains("\"extend_to_time_range\":true");
        assertThat(objectMapper.writeValueAsString(disabled)).doesNotContain("extend_to_time_range");
        assertThat(objectMapper.readValue(objectMapper.writeValueAsString(enabled), BucketSpec.class)).isEqualTo(enabled);
        assertThat(objectMapper.readValue(objectMapper.writeValueAsString(disabled), BucketSpec.class)).isEqualTo(disabled);
    }

    private static Optional<HistogramBounds> bounds(TimeRange timeRange, Time time) {
        return HistogramBounds.create(query(timeRange), pivot(List.of(time), List.of()), time);
    }

    private static Time time(String interval) {
        return Time.builder()
                .field("timestamp")
                .interval(TimeUnitInterval.Builder.builder().timeunit(interval).build())
                .extendToTimeRange(true)
                .build();
    }

    private static Values values(int limit) {
        return Values.builder().field("source").limit(limit).build();
    }

    private static Query query(TimeRange timeRange) {
        return Query.builder().timerange(timeRange).build();
    }

    private static Pivot pivot(List<BucketSpec> rows, List<BucketSpec> columns) {
        return Pivot.builder()
                .id("pivot")
                .rowGroups(rows)
                .columnGroups(columns)
                .series(Count.builder().build())
                .rollup(false)
                .build();
    }
}
