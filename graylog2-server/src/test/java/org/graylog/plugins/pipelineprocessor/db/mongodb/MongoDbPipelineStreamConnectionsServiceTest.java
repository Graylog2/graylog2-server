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
package org.graylog.plugins.pipelineprocessor.db.mongodb;

import org.graylog.plugins.pipelineprocessor.events.PipelineConnectionsChangedEvent;
import org.graylog.plugins.pipelineprocessor.rest.PipelineConnections;
import org.graylog.testing.mongodb.MongoDBExtension;
import org.graylog2.database.MongoCollections;
import org.graylog2.events.ClusterEventBus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MongoDBExtension.class)
@ExtendWith(MockitoExtension.class)
class MongoDbPipelineStreamConnectionsServiceTest {
    @Mock
    private ClusterEventBus clusterEventBus;

    private MongoDbPipelineStreamConnectionsService connectionsService;

    @BeforeEach
    void setUp(MongoCollections mongoCollections) {
        connectionsService = new MongoDbPipelineStreamConnectionsService(mongoCollections, clusterEventBus);
    }

    @Test
    void connectPipelineToStreamsCreatesAndUpdatesConnections() throws Exception {
        connectionsService.save(PipelineConnections.create(null, "stream-1", Set.of("existing-pipeline")));

        connectionsService.connectPipelineToStreams("pipeline-1", Set.of("stream-1", "stream-2"));

        assertThat(connectionsService.load("stream-1").pipelineIds())
                .containsExactlyInAnyOrder("existing-pipeline", "pipeline-1");
        assertThat(connectionsService.load("stream-2").pipelineIds())
                .containsExactlyInAnyOrder("pipeline-1");
        verify(clusterEventBus).post(PipelineConnectionsChangedEvent.create(
                "stream-1", Set.of("existing-pipeline", "pipeline-1")));
        verify(clusterEventBus).post(PipelineConnectionsChangedEvent.create("stream-2", Set.of("pipeline-1")));
    }

    @Test
    void disconnectPipelineFromStreamsOnlyRemovesItFromGivenStreams() throws Exception {
        connectionsService.save(PipelineConnections.create(null, "stream-1", Set.of("pipeline-1", "other-pipeline")));
        connectionsService.save(PipelineConnections.create(null, "stream-2", Set.of("pipeline-1")));

        connectionsService.disconnectPipelineFromStreams("pipeline-1", Set.of("stream-1"));

        assertThat(connectionsService.load("stream-1").pipelineIds()).containsExactlyInAnyOrder("other-pipeline");
        assertThat(connectionsService.load("stream-2").pipelineIds()).containsExactlyInAnyOrder("pipeline-1");
        verify(clusterEventBus).post(PipelineConnectionsChangedEvent.create("stream-1", Set.of("other-pipeline")));
    }

    @Test
    void connectAndDisconnectPipelinesToStream() throws Exception {
        connectionsService.connectPipelinesToStream("stream-1", Set.of("pipeline-1", "pipeline-2"));

        assertThat(connectionsService.load("stream-1").pipelineIds())
                .containsExactlyInAnyOrder("pipeline-1", "pipeline-2");

        connectionsService.disconnectPipelinesFromStream("stream-1", Set.of("pipeline-1"));

        assertThat(connectionsService.load("stream-1").pipelineIds()).containsExactlyInAnyOrder("pipeline-2");
        verify(clusterEventBus).post(PipelineConnectionsChangedEvent.create("stream-1", Set.of("pipeline-2")));
    }
}
