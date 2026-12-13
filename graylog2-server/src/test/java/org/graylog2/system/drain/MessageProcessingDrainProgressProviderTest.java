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
package org.graylog2.system.drain;

import org.graylog2.buffers.OutputBuffer;
import org.graylog2.plugin.buffers.InputBuffer;
import org.graylog2.shared.buffers.ProcessBuffer;
import org.graylog2.shared.journal.LocalKafkaJournal;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MessageProcessingDrainProgressProviderTest {
    @Test
    void readsThePipelineUpstreamFirst() {
        final InputBuffer inputBuffer = mock(InputBuffer.class);
        final LocalKafkaJournal journal = mock(LocalKafkaJournal.class);
        final ProcessBuffer processBuffer = mock(ProcessBuffer.class);
        final OutputBuffer outputBuffer = mock(OutputBuffer.class);
        when(inputBuffer.getUsage()).thenReturn(1L);
        when(journal.getUncommittedEntries()).thenReturn(2L);
        when(processBuffer.getUsage()).thenReturn(3L);
        when(outputBuffer.getUsage()).thenReturn(4L);
        final MessageProcessingDrainProgressProvider provider =
                new MessageProcessingDrainProgressProvider(journal, inputBuffer, processBuffer, outputBuffer);

        assertThat(provider.pendingWork()).containsExactly(
                PendingWork.buffer("Input buffer", 1),
                PendingWork.journal("Message journal", 2),
                PendingWork.buffer("Process buffer", 3),
                PendingWork.buffer("Output buffer", 4));

        // A message that moves on between two reads is then counted by the later one.
        final InOrder inOrder = inOrder(inputBuffer, journal, processBuffer, outputBuffer);
        inOrder.verify(inputBuffer).getUsage();
        inOrder.verify(journal).getUncommittedEntries();
        inOrder.verify(processBuffer).getUsage();
        inOrder.verify(outputBuffer).getUsage();
    }
}
