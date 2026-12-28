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
package org.graylog.plugins.views.search.views;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.common.collect.ImmutableSet;
import org.graylog.plugins.views.search.views.widgets.messagelist.MessageListConfigDTO;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WidgetDTOTest {
    private final ObjectMapper objectMapper = new ObjectMapperProvider().get();

    private static WidgetDTO.Builder widgetBuilder() {
        return WidgetDTO.builder()
                .id("widget-1")
                .type(MessageListConfigDTO.NAME)
                .config(MessageListConfigDTO.Builder.builder()
                        .fields(ImmutableSet.of())
                        .showMessageRow(false)
                        .build());
    }

    @Test
    void roundTripKeepsEmptyState() throws Exception {
        final WidgetDTO widget = widgetBuilder().emptyState("**hi**").build();

        final String json = objectMapper.writeValueAsString(widget);
        assertThat(objectMapper.readTree(json).path(WidgetDTO.FIELD_EMPTY_STATE).asText()).isEqualTo("**hi**");

        final WidgetDTO deserialized = objectMapper.readValue(json, WidgetDTO.class);
        assertThat(deserialized.emptyState()).isEqualTo("**hi**");
    }

    @Test
    void missingFieldDeserializesToNull() throws Exception {
        final String json = objectMapper.writeValueAsString(widgetBuilder().build());
        final String withoutField = objectMapper.writeValueAsString(
                ((ObjectNode) objectMapper.readTree(json)).without(WidgetDTO.FIELD_EMPTY_STATE));

        assertThat(objectMapper.readValue(withoutField, WidgetDTO.class).emptyState()).isNull();
    }

    @Test
    void blankEmptyStateIsNormalizedToNull() {
        assertThat(widgetBuilder().emptyState("   ").build().emptyState()).isNull();
        assertThat(widgetBuilder().emptyState("").build().emptyState()).isNull();
        assertThat(widgetBuilder().emptyState("   ").build().toBuilder().build().emptyState()).isNull();
    }
}
