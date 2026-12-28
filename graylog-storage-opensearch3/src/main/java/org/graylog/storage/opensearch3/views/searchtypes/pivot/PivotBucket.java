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
package org.graylog.storage.opensearch3.views.searchtypes.pivot;

import com.google.common.collect.ImmutableList;
import org.opensearch.client.opensearch._types.aggregations.MultiBucketBase;

public record PivotBucket(ImmutableList<String> keys, MultiBucketBase bucket, boolean isEmptyBucket) {
    public static PivotBucket create(ImmutableList<String> keys, MultiBucketBase bucket) {
        return create(keys, bucket, false);
    }

    public static PivotBucket create(ImmutableList<String> keys, MultiBucketBase bucket, boolean isEmptyBucket) {
        return new PivotBucket(keys, bucket, isEmptyBucket);
    }
}
