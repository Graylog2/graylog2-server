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
package org.graylog2.contentpacks.model.entities;

import com.google.common.collect.ImmutableSet;
import org.graylog.plugins.views.search.views.WidgetDTO;
import org.graylog.plugins.views.search.views.widgets.messagelist.MessageListConfigDTO;
import org.graylog2.contentpacks.EntityDescriptorIds;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

class WidgetEntityTest {
    @Test
    void contentPackRoundTripKeepsEmptyState() {
        final WidgetDTO widget = WidgetDTO.builder()
                .id("widget-1")
                .type(MessageListConfigDTO.NAME)
                .config(MessageListConfigDTO.Builder.builder()
                        .fields(ImmutableSet.of())
                        .showMessageRow(false)
                        .build())
                .emptyState("**nothing here**")
                .build();

        final WidgetEntity entity = widget.toContentPackEntity(EntityDescriptorIds.empty());
        assertThat(entity.emptyState()).isEqualTo("**nothing here**");

        final WidgetDTO restored = entity.toNativeEntity(Collections.emptyMap(), Collections.emptyMap());
        assertThat(restored.emptyState()).isEqualTo("**nothing here**");
    }

    @Test
    void installingFromContentPackCutsOffTooLongEmptyState() {
        final String tooLong = "a".repeat(WidgetDTO.MAX_EMPTY_STATE_LENGTH + 100);

        final WidgetDTO restored = entityWithEmptyState(tooLong).toNativeEntity(Collections.emptyMap(), Collections.emptyMap());

        assertThat(restored.emptyState())
                .isEqualTo("a".repeat(3936) + "… (truncated, 3936 of 4100 characters shown)")
                .hasSizeLessThanOrEqualTo(WidgetDTO.MAX_EMPTY_STATE_LENGTH);
    }

    @Test
    void installingFromContentPackKeepsEmptyStateOfMaximumLength() {
        // Longer than the length kept when truncating, but still within the limit.
        final String atLimit = "a".repeat(WidgetDTO.MAX_EMPTY_STATE_LENGTH);

        final WidgetDTO restored = entityWithEmptyState(atLimit).toNativeEntity(Collections.emptyMap(), Collections.emptyMap());

        assertThat(restored.emptyState()).isEqualTo(atLimit);
    }

    private static WidgetEntity entityWithEmptyState(String emptyState) {
        return WidgetDTO.builder()
                .id("widget-1")
                .type(MessageListConfigDTO.NAME)
                .config(MessageListConfigDTO.Builder.builder()
                        .fields(ImmutableSet.of())
                        .showMessageRow(false)
                        .build())
                .emptyState(emptyState)
                .build()
                .toContentPackEntity(EntityDescriptorIds.empty());
    }
}
