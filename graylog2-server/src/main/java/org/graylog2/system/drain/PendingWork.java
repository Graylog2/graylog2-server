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

import com.fasterxml.jackson.annotation.JsonProperty;

import static java.util.Objects.requireNonNull;

/**
 * Work that a draining node still has to finish before it can be shut down without losing data, e.g. the messages
 * in one of its journals.
 *
 * @param type    what kind of work it is
 * @param name    a human-readable name, e.g. {@code "Message processing"}
 * @param pending how much is left: messages for journals and buffers, running jobs for job schedulers
 */
public record PendingWork(@JsonProperty("type") Type type,
                          @JsonProperty("name") String name,
                          @JsonProperty("pending") long pending) {

    public enum Type {
        /** Messages in a journal on disk. */
        JOURNAL,
        /** Messages in an in-memory buffer. */
        BUFFER,
        /** Running job scheduler jobs. */
        JOBS
    }

    public PendingWork {
        requireNonNull(type, "type");
        requireNonNull(name, "name");
    }

    public static PendingWork journal(String name, long pending) {
        return new PendingWork(Type.JOURNAL, name, pending);
    }

    public static PendingWork buffer(String name, long pending) {
        return new PendingWork(Type.BUFFER, name, pending);
    }

    public static PendingWork jobs(String name, long pending) {
        return new PendingWork(Type.JOBS, name, pending);
    }
}
