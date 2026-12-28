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
package org.graylog.plugins.views.search.searchtypes.pivot;

import org.graylog.plugins.views.search.Query;
import org.graylog.plugins.views.search.searchtypes.pivot.buckets.AutoInterval;
import org.graylog.plugins.views.search.searchtypes.pivot.buckets.Interval;
import org.graylog.plugins.views.search.searchtypes.pivot.buckets.Time;
import org.graylog.plugins.views.search.searchtypes.pivot.buckets.TimeUnitInterval;
import org.graylog.plugins.views.search.searchtypes.pivot.buckets.Values;
import org.graylog2.plugin.indexer.searches.timeranges.AbsoluteRange;
import org.graylog2.plugin.indexer.searches.timeranges.RelativeRange;
import org.graylog2.plugin.indexer.searches.timeranges.TimeRange;
import org.joda.time.DateTimeZone;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PivotTest {
    private static final DateTimeZone BERLIN = DateTimeZone.forID("Europe/Berlin");
    private static final TimeRange FOURTEEN_HOURS = AbsoluteRange.create("2026-03-23T19:39:03.073Z", "2026-03-24T09:21:19.059Z");

    private static Pivot pivot(BucketSpec... rowGroups) {
        return Pivot.builder()
                .id("pivot-1")
                .rowGroups(List.of(rowGroups))
                .series(List.of())
                .rollup(false)
                .build();
    }

    private static Time time(Interval interval, String... fields) {
        return Time.builder().fields(List.of(fields)).interval(interval).build();
    }

    private static PivotResult.RowTimeInterval interval(int quantity, String unit, boolean allMessages) {
        return new PivotResult.RowTimeInterval(quantity, unit, "Europe/Berlin", allMessages);
    }

    private static PivotResult.RowTimeInterval autoInterval(TimeRange timerange, boolean allMessages) {
        return PivotResult.RowTimeInterval.of(AutoInterval.create().toDateInterval(timerange), BERLIN, allMessages);
    }

    private static Query query(TimeRange timerange) {
        return Query.builder().timerange(timerange).build();
    }

    @Test
    void resolvesAutoIntervalForQueryRange() {
        final Pivot pivot = pivot(time(AutoInterval.create(), "timestamp"));

        assertThat(pivot.rowTimeInterval(query(FOURTEEN_HOURS), BERLIN)).contains(autoInterval(FOURTEEN_HOURS, false));
    }

    @Test
    void flagsFixedIntervalForAllMessages() {
        final Pivot pivot = pivot(time(TimeUnitInterval.Builder.builder().timeunit("1d").build(), "timestamp"));

        assertThat(pivot.rowTimeInterval(query(RelativeRange.allTime()), BERLIN)).contains(interval(1, "d", true));
    }

    @Test
    void flagsAutoIntervalForAllMessagesOnlyOnTheWidget() {
        final Pivot pivot = pivot(time(AutoInterval.create(), "timestamp")).toBuilder()
                .timerange(RelativeRange.allTime())
                .build();

        assertThat(pivot.rowTimeInterval(query(FOURTEEN_HOURS), BERLIN)).contains(autoInterval(RelativeRange.allTime(), true));
    }

    @Test
    void emptyForAllMessagesAutoInterval() {
        final Pivot pivot = pivot(time(AutoInterval.create(), "timestamp"));

        assertThat(pivot.rowTimeInterval(query(RelativeRange.allTime()), BERLIN)).isEmpty();
    }

    @Test
    void emptyWhenFirstRowGroupIsNotTime() {
        final Pivot pivot = pivot(Values.builder().field("source").limit(10).build(), time(AutoInterval.create(), "timestamp"));

        assertThat(pivot.rowTimeInterval(query(FOURTEEN_HOURS), BERLIN)).isEmpty();
    }

    @Test
    void emptyForMultiFieldTimeGroup() {
        final Pivot pivot = pivot(time(AutoInterval.create(), "timestamp", "other_time"));

        assertThat(pivot.rowTimeInterval(query(FOURTEEN_HOURS), BERLIN)).isEmpty();
    }

    @Test
    void emptyWithoutRowGroups() {
        assertThat(pivot().rowTimeInterval(query(FOURTEEN_HOURS), BERLIN)).isEmpty();
    }
}
