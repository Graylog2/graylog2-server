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

import jakarta.ws.rs.ForbiddenException;
import org.apache.shiro.subject.Subject;
import org.graylog.plugins.pipelineprocessor.db.PipelineDao;
import org.graylog.plugins.pipelineprocessor.db.PipelineService;
import org.graylog.plugins.pipelineprocessor.db.PipelineStreamConnectionsService;
import org.graylog2.database.entities.DefaultEntityScope;
import org.graylog2.database.entities.EntityScopeService;
import org.graylog2.plugin.streams.Stream;
import org.graylog2.shared.security.RestPermissions;
import org.graylog2.streams.StreamService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Set;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PipelineConnectionsResourceTest {
    private static final String PIPELINE_ID = "pipeline-1";
    private static final String VISIBLE_STREAM = "stream-visible";
    private static final String HIDDEN_STREAM = "stream-hidden";
    private static final String VISIBLE_PIPELINE = "pipeline-visible";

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

        resource = new TestPipelineConnectionsResource(
                connectionsService,
                pipelineService,
                streamService,
                new EntityScopeService(Set.of(new DefaultEntityScope())),
                subject
        );
    }

    @Test
    void connectStreamsToPipelineOnlyConnectsGivenStreams() throws Exception {
        givenPipelineExists(PIPELINE_ID);
        final Stream visibleStream = stream(VISIBLE_STREAM);
        when(streamService.loadByIds(Set.of(VISIBLE_STREAM))).thenReturn(Set.of(visibleStream));

        resource.connectStreamsToPipeline(PipelineReverseConnections.create(PIPELINE_ID, Set.of(VISIBLE_STREAM)));

        verify(connectionsService).connectPipelineToStreams(PIPELINE_ID, Set.of(VISIBLE_STREAM));
        verify(connectionsService, never()).loadAll();
    }

    @Test
    void disconnectStreamsFromPipelineOnlyDisconnectsGivenStreams() throws Exception {
        givenPipelineExists(PIPELINE_ID);
        permissionCheck = permission -> !permission.equals(RestPermissions.STREAMS_READ + ":" + HIDDEN_STREAM);
        final Stream visibleStream = stream(VISIBLE_STREAM);
        when(streamService.loadByIds(Set.of(VISIBLE_STREAM))).thenReturn(Set.of(visibleStream));

        resource.disconnectStreamsFromPipeline(PipelineReverseConnections.create(PIPELINE_ID, Set.of(VISIBLE_STREAM)));

        verify(connectionsService).disconnectPipelineFromStreams(PIPELINE_ID, Set.of(VISIBLE_STREAM));
        verify(connectionsService, never()).loadAll();
    }

    @Test
    void connectStreamsToPipelineRejectsUnreadableStreams() {
        givenPipelineExistsUnchecked(PIPELINE_ID);
        permissionCheck = permission -> !permission.equals(RestPermissions.STREAMS_READ + ":" + HIDDEN_STREAM);
        final Stream hiddenStream = stream(HIDDEN_STREAM);
        when(streamService.loadByIds(Set.of(HIDDEN_STREAM))).thenReturn(Set.of(hiddenStream));

        assertThatThrownBy(() -> resource.connectStreamsToPipeline(
                PipelineReverseConnections.create(PIPELINE_ID, Set.of(HIDDEN_STREAM))
        )).isInstanceOf(ForbiddenException.class);

        verify(connectionsService, never()).connectPipelineToStreams(PIPELINE_ID, Set.of(HIDDEN_STREAM));
    }

    @Test
    void connectPipelinesToStreamUsesAtomicConnectionOperation() throws Exception {
        givenPipelineExists(VISIBLE_PIPELINE);
        final Stream visibleStream = stream(VISIBLE_STREAM);
        when(streamService.load(VISIBLE_STREAM)).thenReturn(visibleStream);

        resource.connectPipelinesToStream(PipelineConnections.create(null, VISIBLE_STREAM, Set.of(VISIBLE_PIPELINE)));

        verify(connectionsService).connectPipelinesToStream(VISIBLE_STREAM, Set.of(VISIBLE_PIPELINE));
    }

    @Test
    void disconnectPipelinesFromStreamUsesAtomicConnectionOperation() throws Exception {
        givenPipelineExists(VISIBLE_PIPELINE);
        final Stream visibleStream = stream(VISIBLE_STREAM);
        when(streamService.load(VISIBLE_STREAM)).thenReturn(visibleStream);

        resource.disconnectPipelinesFromStream(PipelineConnections.create(null, VISIBLE_STREAM, Set.of(VISIBLE_PIPELINE)));

        verify(connectionsService).disconnectPipelinesFromStream(VISIBLE_STREAM, Set.of(VISIBLE_PIPELINE));
    }

    @Test
    void connectPipelinesToStreamRejectsUnreadablePipelines() throws Exception {
        permissionCheck = permission -> !permission.equals(PipelineRestPermissions.PIPELINE_READ + ":" + VISIBLE_PIPELINE);
        final Stream visibleStream = stream(VISIBLE_STREAM);
        when(streamService.load(VISIBLE_STREAM)).thenReturn(visibleStream);

        assertThatThrownBy(() -> resource.connectPipelinesToStream(
                PipelineConnections.create(null, VISIBLE_STREAM, Set.of(VISIBLE_PIPELINE))
        )).isInstanceOf(ForbiddenException.class);

        verifyNoInteractions(connectionsService);
    }

    private void givenPipelineExists(String pipelineId) throws Exception {
        when(pipelineService.load(pipelineId)).thenReturn(pipeline(pipelineId));
    }

    private void givenPipelineExistsUnchecked(String pipelineId) {
        try {
            givenPipelineExists(pipelineId);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private PipelineDao pipeline(String pipelineId) {
        return PipelineDao.create(
                pipelineId,
                DefaultEntityScope.NAME,
                "Pipeline",
                null,
                "pipeline \"Pipeline\" end",
                null,
                null
        );
    }

    private Stream stream(String streamId) {
        final Stream stream = mock(Stream.class);
        lenient().when(stream.getId()).thenReturn(streamId);
        lenient().when(stream.isEditable()).thenReturn(true);
        return stream;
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
