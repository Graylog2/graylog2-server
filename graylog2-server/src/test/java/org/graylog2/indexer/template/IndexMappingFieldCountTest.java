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

import org.graylog2.indexer.indexset.CustomFieldMapping;
import org.graylog2.indexer.indexset.CustomFieldMappings;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class IndexMappingFieldCountTest {
    @Test
    void countsBuiltInFields() {
        assertThat(IndexMappingFieldCount.count(new CustomFieldMappings(), false)).isEqualTo(13);
    }

    @Test
    void countsInternalFieldsWhenDynamicMappingIsDisabled() {
        assertThat(IndexMappingFieldCount.count(new CustomFieldMappings(), true)).isEqualTo(23);
    }

    @Test
    void countsCustomFields() {
        assertThat(IndexMappingFieldCount.count(new CustomFieldMappings(List.of(
                new CustomFieldMapping("custom_field", "long")
        )), false)).isEqualTo(14);
    }

    @Test
    void countsEveryObjectLevelOfDottedFieldPathsOnlyOnce() {
        assertThat(IndexMappingFieldCount.count(new CustomFieldMappings(List.of(
                new CustomFieldMapping("host.os.name", "long"),
                new CustomFieldMapping("host.os.version", "long"),
                new CustomFieldMapping("host.architecture", "long")
        )), false)).isEqualTo(18);
    }
}
