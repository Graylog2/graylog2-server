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

import jakarta.inject.Inject;
import org.graylog2.buffers.OutputBuffer;
import org.graylog2.outputs.BatchedMessageFilterOutput;
import org.graylog2.outputs.DefaultMessageOutput;
import org.graylog2.plugin.buffers.InputBuffer;
import org.graylog2.plugin.outputs.MessageOutput;
import org.graylog2.shared.buffers.ProcessBuffer;
import org.graylog2.shared.journal.Journal;
import org.graylog2.shared.journal.LocalKafkaJournal;

import java.util.List;

/**
 * Reports the messages that this node has not fully processed yet, as a single entry: the messages in the input,
 * process and output buffers, in the current batch of the default output, and the uncommitted entries of the message
 * journal.
 */
public class MessageProcessingDrainProgressProvider implements DrainProgressProvider {
    static final String NAME = "Message processing";

    private final Journal journal;
    private final InputBuffer inputBuffer;
    private final ProcessBuffer processBuffer;
    private final OutputBuffer outputBuffer;
    private final MessageOutput defaultMessageOutput;

    @Inject
    public MessageProcessingDrainProgressProvider(Journal journal,
                                                  InputBuffer inputBuffer,
                                                  ProcessBuffer processBuffer,
                                                  OutputBuffer outputBuffer,
                                                  @DefaultMessageOutput MessageOutput defaultMessageOutput) {
        this.journal = journal;
        this.inputBuffer = inputBuffer;
        this.processBuffer = processBuffer;
        this.outputBuffer = outputBuffer;
        this.defaultMessageOutput = defaultMessageOutput;
    }

    @Override
    public List<PendingWork> pendingWork() {
        // Sample in pipeline order, upstream first: a message that moves on between two reads is then counted by the
        // second one. The other way round, the last messages of the input buffer could move into the journal after
        // the journal was read and before the input buffer was, and be missed by both.
        final long inputBufferMessages = inputBuffer.getUsage();
        // Only the on-disk journal belongs to this node. Without one (journal disabled, or an external message
        // queue), the buffers are all there is to drain.
        final LocalKafkaJournal localJournal = journal instanceof LocalKafkaJournal local ? local : null;
        final long journalEntries = localJournal != null ? localJournal.getUncommittedEntries() : 0;
        final long processBufferMessages = processBuffer.getUsage();
        final long outputBufferMessages = outputBuffer.getUsage();
        final long outputBatchMessages = defaultOutputBatchMessages();
        final long downstreamMessages = processBufferMessages + outputBufferMessages + outputBatchMessages;

        if (localJournal == null) {
            return List.of(PendingWork.buffer(NAME, inputBufferMessages + downstreamMessages));
        }
        // The messages downstream of the journal are normally uncommitted journal entries too, because they are only
        // acknowledged once the output has written them, so a sum would count them twice. Acknowledgements can arrive
        // out of order, though: a later committed offset then hides an earlier message that is still in flight. The
        // max keeps the entry above 0 in that case, and undercounts by at most those few messages.
        return List.of(PendingWork.journal(NAME, inputBufferMessages + Math.max(journalEntries, downstreamMessages)));
    }

    private long defaultOutputBatchMessages() {
        // The default output can be replaced through the configuration. Only the built-in one batches messages.
        return defaultMessageOutput instanceof BatchedMessageFilterOutput batched ? batched.pendingMessages() : 0;
    }
}
