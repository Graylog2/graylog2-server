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
import org.graylog2.plugin.buffers.InputBuffer;
import org.graylog2.shared.buffers.ProcessBuffer;
import org.graylog2.shared.journal.Journal;
import org.graylog2.shared.journal.LocalKafkaJournal;

import java.util.ArrayList;
import java.util.List;

/**
 * Reports the messages that have not been fully processed yet: the uncommitted entries of the message journal and
 * the messages in the input, process and output buffers.
 */
public class MessageProcessingDrainProgressProvider implements DrainProgressProvider {
    private final Journal journal;
    private final InputBuffer inputBuffer;
    private final ProcessBuffer processBuffer;
    private final OutputBuffer outputBuffer;

    @Inject
    public MessageProcessingDrainProgressProvider(Journal journal,
                                                  InputBuffer inputBuffer,
                                                  ProcessBuffer processBuffer,
                                                  OutputBuffer outputBuffer) {
        this.journal = journal;
        this.inputBuffer = inputBuffer;
        this.processBuffer = processBuffer;
        this.outputBuffer = outputBuffer;
    }

    @Override
    public List<PendingWork> pendingWork() {
        // Sample in pipeline order, upstream first: a message that moves on between two reads is then counted by the
        // second one. The other way round, the last messages of the input buffer could move into the journal after
        // the journal was read and before the input buffer was, and be missed by both.
        final List<PendingWork> pendingWork = new ArrayList<>(4);
        pendingWork.add(PendingWork.buffer("Input buffer", inputBuffer.getUsage()));
        // Only the on-disk journal belongs to this node. Without one (journal disabled, or an external message
        // queue), the buffers are all there is to drain.
        if (journal instanceof LocalKafkaJournal localKafkaJournal) {
            pendingWork.add(PendingWork.journal("Message journal", localKafkaJournal.getUncommittedEntries()));
        }
        pendingWork.add(PendingWork.buffer("Process buffer", processBuffer.getUsage()));
        pendingWork.add(PendingWork.buffer("Output buffer", outputBuffer.getUsage()));
        return pendingWork;
    }
}
