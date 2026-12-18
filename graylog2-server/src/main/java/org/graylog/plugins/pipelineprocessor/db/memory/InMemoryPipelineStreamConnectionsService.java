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
package org.graylog.plugins.pipelineprocessor.db.memory;

import com.google.common.collect.ImmutableSet;
import jakarta.inject.Inject;
import org.graylog.plugins.pipelineprocessor.db.PipelineStreamConnectionsService;
import org.graylog.plugins.pipelineprocessor.events.PipelineConnectionsChangedEvent;
import org.graylog.plugins.pipelineprocessor.rest.PipelineConnections;
import org.graylog2.database.NotFoundException;
import org.graylog2.events.ClusterEventBus;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

public class InMemoryPipelineStreamConnectionsService implements PipelineStreamConnectionsService {
    // poor man's id generator
    private final AtomicLong idGen = new AtomicLong(0);

    private final Map<String, PipelineConnections> store = new ConcurrentHashMap<>();
    private final ClusterEventBus clusterBus;

    @Inject
    public InMemoryPipelineStreamConnectionsService(ClusterEventBus clusterBus) {
        this.clusterBus = clusterBus;
    }

    @Override
    public PipelineConnections save(PipelineConnections connections) {
        PipelineConnections toSave = connections.id() != null
                ? connections
                : connections.toBuilder().id(createId()).build();
        store.put(toSave.id(), toSave);
        clusterBus.post(PipelineConnectionsChangedEvent.create(toSave.streamId(), toSave.pipelineIds()));

        return toSave;
    }

    @Override
    public PipelineConnections load(String streamId) throws NotFoundException {
        final PipelineConnections connections = store.get(streamId);
        if (connections == null) {
            throw new NotFoundException("No such pipeline connections for stream " + streamId);
        }
        return connections;
    }

    @Override
    public Set<PipelineConnections> loadAll() {
        return ImmutableSet.copyOf(store.values());
    }

    @Override
    public Set<PipelineConnections> loadByPipelineId(String pipelineId) {
        return store.values().stream()
                .filter(connection -> connection.pipelineIds().contains(pipelineId))
                .collect(Collectors.toSet());
    }

    @Override
    public void delete(String streamId) {
        try {
            final PipelineConnections connections = load(streamId);
            final Set<String> pipelineIds = connections.pipelineIds();

            store.remove(connections.id());
            clusterBus.post(PipelineConnectionsChangedEvent.create(streamId, pipelineIds));
        } catch (NotFoundException e) {
            // Do nothing
        }
    }

    @Override
    public Map<String, PipelineConnections> loadByStreamIds(Collection<String> streamIds) {
        return streamIds.stream()
                .collect(Collectors.toMap(streamId -> streamId, store::get));
    }

    @Override
    public void connectPipelineToStreams(String pipelineId, Set<String> streamIds) {
        streamIds.forEach(streamId -> connectPipelinesToStream(streamId, Set.of(pipelineId)));
    }

    @Override
    public void disconnectPipelineFromStreams(String pipelineId, Set<String> streamIds) {
        streamIds.forEach(streamId -> disconnectPipelinesFromStream(streamId, Set.of(pipelineId)));
    }

    @Override
    public void connectPipelinesToStream(String streamId, Set<String> pipelineIds) {
        updatePipelines(streamId, pipelineIds, true);
    }

    @Override
    public void disconnectPipelinesFromStream(String streamId, Set<String> pipelineIds) {
        updatePipelines(streamId, pipelineIds, false);
    }

    private void updatePipelines(String streamId, Set<String> pipelineIds, boolean connect) {
        if (pipelineIds.isEmpty()) {
            return;
        }

        final PipelineConnections existing = store.values().stream()
                .filter(connections -> connections.streamId().equals(streamId))
                .findFirst()
                .orElse(null);
        if (existing == null && !connect) {
            return;
        }

        final PipelineConnections base = existing != null
                ? existing
                : PipelineConnections.create(null, streamId, Set.of());
        final Set<String> updatedPipelineIds = new HashSet<>(base.pipelineIds());
        if (connect) {
            updatedPipelineIds.addAll(pipelineIds);
        } else {
            updatedPipelineIds.removeAll(pipelineIds);
        }

        save(base.toBuilder().pipelineIds(updatedPipelineIds).build());
    }

    private String createId() {
        return String.valueOf(idGen.incrementAndGet());
    }
}
