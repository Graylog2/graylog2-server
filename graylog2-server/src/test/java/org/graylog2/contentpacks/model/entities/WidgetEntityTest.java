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
}
