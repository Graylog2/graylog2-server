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
package org.graylog.plugins.pipelineprocessor.rest;

import org.apache.shiro.subject.Subject;
import org.graylog.plugins.pipelineprocessor.db.PipelineDao;
import org.graylog.plugins.pipelineprocessor.db.PipelineService;
import org.graylog.plugins.pipelineprocessor.db.PipelineStreamConnectionsService;
import org.graylog2.database.NotFoundException;
import org.graylog2.database.entities.DefaultEntityScope;
import org.graylog2.database.entities.EntityScopeService;
import org.graylog2.plugin.streams.Stream;
import org.graylog2.shared.security.RestPermissions;
import org.graylog2.streams.StreamService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PipelineConnectionsResourceTest {
    private static final String PIPELINE_ID = "pipeline-1";
    private static final String VISIBLE_STREAM = "stream-visible";
    private static final String HIDDEN_STREAM = "stream-hidden";
    private static final String VISIBLE_PIPELINE = "pipeline-visible";
    private static final String HIDDEN_PIPELINE = "pipeline-hidden";

    @Mock
    private PipelineStreamConnectionsService connectionsService;

    @Mock
    private PipelineService pipelineService;

    @Mock
    private StreamService streamService;

    @Mock
    private Subject subject;

    private Predicate<String> permissionCheck;
    private PipelineConnectionsResource resource;

    @BeforeEach
    void setUp() {
        permissionCheck = permission -> true;
        lenient().when(subject.isPermitted(anyString())).thenAnswer(invocation -> permissionCheck.test(invocation.getArgument(0)));
        lenient().when(subject.getPrincipal()).thenReturn("test-user");
        lenient().when(connectionsService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        resource = new TestPipelineConnectionsResource(
                connectionsService,
                pipelineService,
                streamService,
                new EntityScopeService(Set.of(new DefaultEntityScope())),
                subject
        );
    }

    @Test
    void connectStreamsKeepsConnectionsToStreamsTheUserCannotRead() throws Exception {
        givenPipelineExists(PIPELINE_ID);
        permissionCheck = permission -> !permission.equals(RestPermissions.STREAMS_READ + ":" + HIDDEN_STREAM);

        final PipelineConnections visibleConnection = connections("visible-connection", VISIBLE_STREAM, PIPELINE_ID);
        final PipelineConnections hiddenConnection = connections("hidden-connection", HIDDEN_STREAM, PIPELINE_ID);
        final Stream visibleStream = stream(VISIBLE_STREAM);
        when(connectionsService.loadAll()).thenReturn(Set.of(visibleConnection, hiddenConnection));
        when(streamService.loadByIds(Set.of(VISIBLE_STREAM))).thenReturn(Set.of(visibleStream));
        when(connectionsService.load(VISIBLE_STREAM)).thenReturn(visibleConnection);

        final Set<PipelineConnections> result = resource.connectStreams(
                PipelineReverseConnections.create(PIPELINE_ID, Set.of(VISIBLE_STREAM))
        );

        assertThat(hiddenConnection.pipelineIds()).contains(PIPELINE_ID);
        assertThat(result).noneMatch(connection -> connection.streamId().equals(HIDDEN_STREAM));
        verify(connectionsService, never()).save(hiddenConnection);
    }

    @Test
    void connectStreamsRemovesConnectionsToStreamsTheUserCanRead() throws Exception {
        givenPipelineExists(PIPELINE_ID);

        final PipelineConnections visibleConnection = connections("visible-connection", VISIBLE_STREAM, PIPELINE_ID);
        when(connectionsService.loadAll()).thenReturn(Set.of(visibleConnection));
        when(streamService.loadByIds(Set.of())).thenReturn(Set.of());

        resource.connectStreams(PipelineReverseConnections.create(PIPELINE_ID, Set.of()));

        assertThat(visibleConnection.pipelineIds()).doesNotContain(PIPELINE_ID);
        verify(connectionsService).save(visibleConnection);
    }

    @Test
    void connectPipelinesCreatesConnectionsWhenNoneExist() throws Exception {
        givenPipelineExists(VISIBLE_PIPELINE);

        final Stream visibleStream = stream(VISIBLE_STREAM);
        when(streamService.load(VISIBLE_STREAM)).thenReturn(visibleStream);
        when(connectionsService.load(VISIBLE_STREAM)).thenThrow(new NotFoundException());

        final PipelineConnections result = resource.connectPipelines(
                PipelineConnections.create(null, VISIBLE_STREAM, Set.of(VISIBLE_PIPELINE))
        );

        final ArgumentCaptor<PipelineConnections> savedConnection = ArgumentCaptor.forClass(PipelineConnections.class);
        verify(connectionsService).save(savedConnection.capture());
        assertThat(savedConnection.getValue().pipelineIds()).containsExactlyInAnyOrder(VISIBLE_PIPELINE);
        assertThat(result.pipelineIds()).containsExactlyInAnyOrder(VISIBLE_PIPELINE);
    }

    @Test
    void connectPipelinesKeepsConnectionsToPipelinesTheUserCannotRead() throws Exception {
        permissionCheck = permission -> !permission.equals(PipelineRestPermissions.PIPELINE_READ + ":" + HIDDEN_PIPELINE);

        final Stream visibleStream = stream(VISIBLE_STREAM);
        when(streamService.load(VISIBLE_STREAM)).thenReturn(visibleStream);
        when(connectionsService.load(VISIBLE_STREAM)).thenReturn(
                connections("connection", VISIBLE_STREAM, VISIBLE_PIPELINE, HIDDEN_PIPELINE)
        );

        final PipelineConnections result = resource.connectPipelines(
                PipelineConnections.create(null, VISIBLE_STREAM, new HashSet<>())
        );

        final ArgumentCaptor<PipelineConnections> savedConnection = ArgumentCaptor.forClass(PipelineConnections.class);
        verify(connectionsService).save(savedConnection.capture());
        assertThat(savedConnection.getValue().pipelineIds()).containsExactlyInAnyOrder(HIDDEN_PIPELINE);
        assertThat(result.pipelineIds()).doesNotContain(HIDDEN_PIPELINE);
    }

    private void givenPipelineExists(String pipelineId) throws Exception {
        final PipelineDao pipeline = PipelineDao.create(
                pipelineId,
                DefaultEntityScope.NAME,
                "Pipeline",
                null,
                "pipeline \"Pipeline\" end",
                null,
                null
        );
        when(pipelineService.load(pipelineId)).thenReturn(pipeline);
    }

    private Stream stream(String streamId) {
        final Stream stream = mock(Stream.class);
        lenient().when(stream.getId()).thenReturn(streamId);
        lenient().when(stream.isEditable()).thenReturn(true);
        return stream;
    }

    private PipelineConnections connections(String id, String streamId, String... pipelineIds) {
        return PipelineConnections.create(id, streamId, new HashSet<>(Set.of(pipelineIds)));
    }

    private static class TestPipelineConnectionsResource extends PipelineConnectionsResource {
        private final Subject subject;

        TestPipelineConnectionsResource(PipelineStreamConnectionsService connectionsService,
                                        PipelineService pipelineService,
                                        StreamService streamService,
                                        EntityScopeService entityScopeService,
                                        Subject subject) {
            super(connectionsService, pipelineService, streamService, entityScopeService);
            this.subject = subject;
        }

        @Override
        protected Subject getSubject() {
            return subject;
        }
    }
}
