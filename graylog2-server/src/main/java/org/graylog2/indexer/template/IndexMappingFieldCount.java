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
package org.graylog2.indexer.template;

import org.graylog2.indexer.indexset.CustomFieldMappings;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Counts the fields a message index template creates before any document is indexed.
 */
public final class IndexMappingFieldCount {
    private static final IndexMapping MAPPING = new IndexMapping() {
        @Override
        Map<String, Object> dynamicStrings() {
            return Map.of();
        }
    };

    private IndexMappingFieldCount() {
    }

    @SuppressWarnings("unchecked")
    public static int count(final CustomFieldMappings customFieldMappings, final boolean dynamicMappingDisabled) {
        final Map<String, Object> properties = (Map<String, Object>) MAPPING
                .messageMapping("standard", customFieldMappings, dynamicMappingDisabled)
                .get(IndexMapping.PROPERTIES);
        return countFieldPaths(properties.keySet());
    }

    private static int countFieldPaths(final Collection<String> fieldNames) {
        final Set<String> countedFields = new HashSet<>();
        for (final String fieldName : fieldNames) {
            countedFields.add(fieldName);
            int separator = fieldName.indexOf('.');
            while (separator > 0) {
                countedFields.add(fieldName.substring(0, separator));
                separator = fieldName.indexOf('.', separator + 1);
            }
        }
        return countedFields.size();
    }
}
