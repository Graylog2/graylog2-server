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

import org.graylog2.indexer.ranges.IndexRange;
import org.graylog2.plugin.Tools;
import org.graylog2.plugin.indexer.searches.timeranges.AbsoluteRange;
import org.graylog2.plugin.indexer.searches.timeranges.TimeRange;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;

import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;
import java.util.Set;

public interface IndexLookup {
    Set<String> indexNamesForStreamsInTimeRange(Collection<String> streamIds,
                                                TimeRange timeRange);

    Set<IndexRange> indexRangesForStreamsInTimeRange(Collection<String> streamIds,
                                                     TimeRange timeRange);

    /**
     * Finds the index range with the lowest begin among the indices that hold messages of one of the streams. Leaves out
     * indices whose range is unknown, with a begin and end of 0, such as the write index before it rotates.
     * <p>
     * The default implementation loads all ranges up to now; implementations should override it with a cheaper lookup.
     */
    default Optional<IndexRange> oldestIndexRangeForStreams(Collection<String> streamIds) {
        return indexRangesForStreamsInTimeRange(streamIds, AbsoluteRange.create(new DateTime(0L, DateTimeZone.UTC), Tools.nowUTC()))
                .stream()
                .filter(range -> range.begin().getMillis() != 0 || range.end().getMillis() != 0)
                .min(Comparator.comparing(IndexRange::begin));
    }
}
