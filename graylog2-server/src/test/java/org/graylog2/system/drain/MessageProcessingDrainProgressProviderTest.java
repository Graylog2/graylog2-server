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
import org.graylog2.outputs.BatchedMessageFilterOutput;
import org.graylog2.plugin.buffers.InputBuffer;
import org.graylog2.plugin.outputs.MessageOutput;
import org.graylog2.shared.buffers.ProcessBuffer;
import org.graylog2.shared.journal.Journal;
import org.graylog2.shared.journal.LocalKafkaJournal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MessageProcessingDrainProgressProviderTest {
    private final InputBuffer inputBuffer = mock(InputBuffer.class);
    private final LocalKafkaJournal localJournal = mock(LocalKafkaJournal.class);
    private final ProcessBuffer processBuffer = mock(ProcessBuffer.class);
    private final OutputBuffer outputBuffer = mock(OutputBuffer.class);
    private final BatchedMessageFilterOutput defaultOutput = mock(BatchedMessageFilterOutput.class);

    @BeforeEach
    void setUp() {
        when(inputBuffer.getUsage()).thenReturn(1L);
        when(processBuffer.getUsage()).thenReturn(2L);
        when(outputBuffer.getUsage()).thenReturn(3L);
        when(defaultOutput.pendingMessages()).thenReturn(4L);
    }

    @Test
    void countsTheMessagesDownstreamOfTheJournalAsJournalEntries() {
        when(localJournal.getUncommittedEntries()).thenReturn(20L);

        // The messages in the process and output buffers and in the batch are uncommitted journal entries as well.
        assertThat(provider(localJournal, defaultOutput).pendingWork())
                .containsExactly(PendingWork.journal("Message processing", 1 + 20));
    }

    @Test
    void countsTheMessagesDownstreamOfTheJournalThatAnOutOfOrderCommitHides() {
        when(localJournal.getUncommittedEntries()).thenReturn(0L);

        assertThat(provider(localJournal, defaultOutput).pendingWork())
                .containsExactly(PendingWork.journal("Message processing", 1 + 2 + 3 + 4));
    }

    @Test
    void addsUpTheBuffersWithoutALocalJournal() {
        assertThat(provider(mock(Journal.class), defaultOutput).pendingWork())
                .containsExactly(PendingWork.buffer("Message processing", 1 + 2 + 3 + 4));
    }

    @Test
    void countsNoBatchForADefaultOutputThatDoesNotBatch() {
        assertThat(provider(mock(Journal.class), mock(MessageOutput.class)).pendingWork())
                .containsExactly(PendingWork.buffer("Message processing", 1 + 2 + 3));
    }

    @Test
    void readsThePipelineUpstreamFirst() {
        provider(localJournal, defaultOutput).pendingWork();

        // A message that moves on between two reads is then counted by the later one.
        final InOrder inOrder = inOrder(inputBuffer, localJournal, processBuffer, outputBuffer, defaultOutput);
        inOrder.verify(inputBuffer).getUsage();
        inOrder.verify(localJournal).getUncommittedEntries();
        inOrder.verify(processBuffer).getUsage();
        inOrder.verify(outputBuffer).getUsage();
        inOrder.verify(defaultOutput).pendingMessages();
    }

    private MessageProcessingDrainProgressProvider provider(Journal journal, MessageOutput defaultMessageOutput) {
        return new MessageProcessingDrainProgressProvider(journal, inputBuffer, processBuffer, outputBuffer,
                defaultMessageOutput);
    }
}
