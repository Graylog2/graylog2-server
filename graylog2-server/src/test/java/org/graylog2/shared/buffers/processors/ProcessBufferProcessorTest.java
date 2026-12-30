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
package org.graylog2.shared.buffers.processors;

import com.codahale.metrics.MetricRegistry;
import com.google.common.eventbus.EventBus;
import org.graylog.failure.FailureSubmissionService;
import org.graylog2.buffers.OutputBuffer;
import org.graylog2.messageprocessors.OrderedMessageProcessors;
import org.graylog2.plugin.Message;
import org.graylog2.plugin.TestMessageFactory;
import org.graylog2.plugin.Tools;
import org.graylog2.plugin.buffers.MessageEvent;
import org.graylog2.plugin.cluster.ClusterConfigService;
import org.graylog2.plugin.messageprocessors.MessageProcessor;
import org.graylog2.plugin.streams.Stream;
import org.graylog2.streams.StreamMetrics;
import org.graylog2.system.processing.ProcessingStatusRecorder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProcessBufferProcessorTest {

    @Mock
    private OrderedMessageProcessors orderedMessageProcessors;
    @Mock
    private OutputBuffer outputBuffer;
    @Mock
    private ProcessingStatusRecorder processingStatusRecorder;
    @Mock
    private MessageULIDGenerator messageULIDGenerator;
    @Mock
    private DecodingProcessor decodingProcessor;
    @Mock
    private FailureSubmissionService failureSubmissionService;
    @Mock
    private StreamMetrics streamMetrics;
    @Mock
    private ClusterConfigService clusterConfigService;
    @Mock
    private Stream defaultStream;

    private ProcessBufferProcessor underTest;

    @BeforeEach
    void setUp() {
        underTest = new ProcessBufferProcessor(
                new MetricRegistry(),
                orderedMessageProcessors,
                outputBuffer,
                processingStatusRecorder,
                messageULIDGenerator,
                decodingProcessor,
                () -> defaultStream,
                failureSubmissionService,
                streamMetrics,
                clusterConfigService,
                new EventBus());
    }

    @Test
    void messageIsWrittenToOutputWhenProcessorThrowsAndFailureHandlingKeepsIt() throws Exception {
        final Message message = new TestMessageFactory().createMessage("foo", "bar", Tools.nowUTC());
        message.setReceiveTime(Tools.nowUTC());
        final MessageProcessor throwingProcessor = messages -> {
            throw new IllegalStateException("boom");
        };
        when(orderedMessageProcessors.iterator()).thenReturn(List.of(throwingProcessor).iterator());
        when(defaultStream.getId()).thenReturn("default-stream");
        when(messageULIDGenerator.createULID(message)).thenReturn("ulid-1");
        when(clusterConfigService.getOrDefault(TimeStampConfig.class, TimeStampConfig.getDefault()))
                .thenReturn(TimeStampConfig.getDefault());
        when(failureSubmissionService.submitUnknownProcessingError(any(), anyString())).thenReturn(true);

        final MessageEvent event = new MessageEvent();
        event.setMessage(message);
        underTest.onEvent(event);

        verify(outputBuffer).insertBlocking(message);
        assertThat(message.getField(Message.FIELD_GL2_MESSAGE_ID)).isEqualTo("ulid-1");
        assertThat(message.getField(Message.FIELD_GL2_PROCESSING_DURATION_MS)).isNotNull();
    }

    @Test
    void messageIsNotWrittenToOutputWhenProcessorThrowsAndFailureHandlingFiltersIt() throws Exception {
        final Message message = new TestMessageFactory().createMessage("foo", "bar", Tools.nowUTC());
        final MessageProcessor throwingProcessor = messages -> {
            throw new IllegalStateException("boom");
        };
        when(orderedMessageProcessors.iterator()).thenReturn(List.of(throwingProcessor).iterator());
        when(failureSubmissionService.submitUnknownProcessingError(any(), anyString())).thenReturn(false);

        final MessageEvent event = new MessageEvent();
        event.setMessage(message);
        underTest.onEvent(event);

        verify(outputBuffer, never()).insertBlocking(any());
    }
}
