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
package org.graylog.plugins.pipelineprocessor.db;

import org.graylog.plugins.pipelineprocessor.rest.PipelineConnections;
import org.graylog2.database.NotFoundException;

import java.util.Collection;
import java.util.Map;
import java.util.Set;

public interface PipelineStreamConnectionsService {
    PipelineConnections save(PipelineConnections connections);

    PipelineConnections load(String streamId) throws NotFoundException;

    Set<PipelineConnections> loadAll();

    Set<PipelineConnections> loadByPipelineId(String pipelineId);

    void delete(String streamId);

    Map<String, PipelineConnections> loadByStreamIds(Collection<String> streamIds);

    void connectPipelineToStreams(String pipelineId, Set<String> streamIds);

    void disconnectPipelineFromStreams(String pipelineId, Set<String> streamIds);

    void connectPipelinesToStream(String streamId, Set<String> pipelineIds);

    void disconnectPipelinesFromStream(String streamId, Set<String> pipelineIds);
}
