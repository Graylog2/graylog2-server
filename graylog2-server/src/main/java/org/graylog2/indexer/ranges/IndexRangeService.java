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

import org.bson.conversions.Bson;
import org.graylog2.database.NotFoundException;
import org.joda.time.DateTime;

import java.util.Optional;
import java.util.SortedSet;
import java.util.function.Predicate;

public interface IndexRangeService {
    IndexRange get(String index) throws NotFoundException;

    SortedSet<IndexRange> find(DateTime begin, DateTime end);

    SortedSet<IndexRange> findAll();

    SortedSet<IndexRange> find(Bson query);

    /**
     * Finds the index range with the lowest begin that matches the query and the filter. Leaves out indices whose range
     * is unknown, with a begin and end of 0: the write index before it rotates, and indices whose range calculation
     * failed. The filter sees the matching ranges in the order of their begin, and the search stops at the first range
     * it accepts.
     */
    Optional<IndexRange> findOldest(Bson query, Predicate<IndexRange> filter);

    void save(IndexRange indexRange);

    boolean renameIndex(String from, String to);

    boolean remove(String index);

    IndexRange calculateRange(String index);

    /**
     * Recalculates and saves the index range for the specified index.
     *
     * @param index the name of the index to recalculate the range for
     * @return true if the operation was successful, false otherwise
     */
    boolean calculateRangeAndSave(String index);

    IndexRange createUnknownRange(String index);
}
