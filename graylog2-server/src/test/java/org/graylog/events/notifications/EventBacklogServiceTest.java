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
package org.graylog.events.notifications;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import org.graylog.events.event.EventDto;
import org.graylog.events.processor.DBEventDefinitionService;
import org.graylog.events.processor.EventDefinitionDto;
import org.graylog.events.processor.EventProcessor;
import org.graylog2.indexer.IndexNotFoundException;
import org.graylog2.plugin.MessageSummary;
import org.joda.time.DateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventBacklogServiceTest {
    private static final String EVENT_DEFINITION_TYPE = "aggregation-v1";
    private static final String EVENT_DEFINITION_ID = "54e3deadbeefdeadbeefaffe";

    @Mock
    private DBEventDefinitionService eventDefinitionService;
    @Mock
    private EventDefinitionDto eventDefinition;
    @Mock
    private EventProcessor eventProcessor;
    @Mock
    private MessageSummary sourceMessage;

    private EventBacklogService backlogService;

    @BeforeEach
    void setUp() {
        final EventProcessor.Factory<EventProcessor> processorFactory = definition -> eventProcessor;
        backlogService = new EventBacklogService(Map.of(EVENT_DEFINITION_TYPE, processorFactory), eventDefinitionService);
        when(eventDefinitionService.get(EVENT_DEFINITION_ID)).thenReturn(Optional.of(eventDefinition));
    }

    @Test
    void returnsSourceMessages() throws Exception {
        doAnswer(invocation -> {
            final Consumer<List<MessageSummary>> messageConsumer = invocation.getArgument(1);
            messageConsumer.accept(List.of(sourceMessage));
            return null;
        }).when(eventProcessor).sourceMessagesForEvent(any(), any(), anyLong());

        assertThat(backlogService.getMessagesForEvent(event(), 1)).containsExactly(sourceMessage);
    }

    @Test
    void returnsEmptyBacklogWhenIndexOfSourceMessageIsMissing() throws Exception {
        doThrow(new IndexNotFoundException("Error getting message")).when(eventProcessor)
                .sourceMessagesForEvent(any(), any(), anyLong());

        assertThat(backlogService.getMessagesForEvent(event(), 1)).isEmpty();
    }

    private EventDto event() {
        return EventDto.builder()
                .id("01DF119QKMPCR5VWBXS8783799")
                .eventDefinitionType(EVENT_DEFINITION_TYPE)
                .eventDefinitionId(EVENT_DEFINITION_ID)
                .originContext("urn:graylog:message:es:graylog_0:199a616d-4d48-4155-b4fc-339b1c3129b2")
                .eventTimestamp(DateTime.parse("2019-08-21T07:48:01.326Z"))
                .processingTimestamp(DateTime.parse("2019-08-21T07:48:02.326Z"))
                .message("message")
                .source("source")
                .keyTuple(ImmutableList.of())
                .priority(1)
                .alert(true)
                .fields(ImmutableMap.of())
                .groupByFields(ImmutableMap.of())
                .build();
    }
}
