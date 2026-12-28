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

import org.graylog.plugins.views.search.Query;
import org.graylog.plugins.views.search.searchtypes.pivot.BucketSpec;
import org.graylog.plugins.views.search.searchtypes.pivot.Pivot;
import org.graylog2.plugin.Message;
import org.graylog2.plugin.Tools;
import org.graylog2.plugin.indexer.searches.timeranges.TimeRange;
import org.joda.time.DateTime;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The first and last point in time (both inclusive) a date histogram should at least have buckets for.
 */
public record HistogramBounds(DateTime min, DateTime max) {
    // Leaves enough room to the default of 65,535 for `search.max_buckets`, which fails the search when it is exceeded.
    static final long MAX_BUCKETS = 20_000;

    /**
     * @return The bounds, or an empty optional if the histogram should only cover the range between the first and last message.
     */
    public static Optional<HistogramBounds> create(Query query, Pivot pivot, Time time) {
        // The time range of a search only applies to the timestamp field.
        if (!time.extendToTimeRange() || !time.fields().equals(List.of(Message.FIELD_TIMESTAMP))) {
            return Optional.empty();
        }

        final TimeRange timeRange = query.effectiveTimeRange(pivot);
        if (timeRange.isAllMessages()) {
            return Optional.empty();
        }

        final DateTime from = timeRange.getFrom();
        final DateTime now = Tools.nowUTC();
        // There are no buckets for the future, a count of 0 would be misleading there.
        final DateTime to = timeRange.getTo().isAfter(now) ? now : timeRange.getTo();
        if (!from.isBefore(to) || exceedsMaxBuckets(pivot, time, timeRange, from, to)) {
            return Optional.empty();
        }

        // The end of a time range is exclusive.
        return Optional.of(new HistogramBounds(from, to.minusMillis(1)));
    }

    private static boolean exceedsMaxBuckets(Pivot pivot, Time time, TimeRange timeRange, DateTime from, DateTime to) {
        final List<BucketSpec> groups = new ArrayList<>(pivot.rowGroups());
        groups.addAll(pivot.columnGroups());

        // The histogram is created for each bucket of the preceding groups.
        double buckets = 1;
        for (final BucketSpec group : groups.subList(0, groups.lastIndexOf(time) + 1)) {
            if (group instanceof Values values) {
                buckets *= values.limit();
            } else if (group instanceof Time histogram) {
                final long interval = toMillis(histogram.interval().toDateInterval(timeRange));
                buckets *= Math.ceil((double) (to.getMillis() - from.getMillis()) / interval) + 1;
            }
        }
        return buckets > MAX_BUCKETS;
    }

    private static long toMillis(DateInterval interval) {
        final Duration unit = switch (interval.getUnit()) {
            case "ms" -> Duration.ofMillis(1);
            case "s" -> Duration.ofSeconds(1);
            case "m" -> Duration.ofMinutes(1);
            case "h" -> Duration.ofHours(1);
            case "d" -> Duration.ofDays(1);
            case "w" -> Duration.ofDays(7);
            case "M" -> Duration.ofDays(30);
            default -> throw new IllegalArgumentException("Invalid time unit: " + interval.getUnit());
        };
        return unit.multipliedBy(interval.getQuantity().longValue()).toMillis();
    }
}
