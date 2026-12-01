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
package org.graylog.datanode.opensearch.statemachine.tracer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.graylog.datanode.DatanodeTestUtils;
import org.graylog.datanode.opensearch.OpensearchProcess;
import org.graylog.datanode.opensearch.statemachine.OpensearchEvent;
import org.graylog.datanode.opensearch.statemachine.OpensearchState;
import org.graylog.storage.opensearch3.OfficialOpensearchClient;
import org.graylog2.security.JwtSecret;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch.generic.Body;
import org.opensearch.client.opensearch.generic.OpenSearchGenericClient;
import org.opensearch.client.opensearch.generic.Request;
import org.opensearch.client.opensearch.generic.Response;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OpensearchSecurityConfigSyncTest {

    private static final JwtSecret JWT_SECRET = new JwtSecret("thisisverysecretpasswordthisisverysecretpasswordthisisverysecret");
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @TempDir
    private Path tempDir;

    private OpensearchProcess process;
    private OpensearchSecurityConfigSync sync;
    private OfficialOpensearchClient client;

    @BeforeEach
    void setUp() throws Exception {
        process = mock(OpensearchProcess.class);
        sync = new OpensearchSecurityConfigSync(process, JWT_SECRET, DatanodeTestUtils.datanodeConfiguration(Map.of(), tempDir), OBJECT_MAPPER);
    }

    @Test
    void replacesSecurityConfigOnManagerNode() throws Exception {
        final OpenSearchGenericClient generic = adminClient(200);
        when(process.isManagerNode()).thenReturn(true);

        becomeAvailable();

        final ArgumentCaptor<Request> captor = ArgumentCaptor.forClass(Request.class);
        verify(generic).execute(captor.capture());
        final Request request = captor.getValue();
        assertThat(request.getMethod()).isEqualTo("PUT");
        assertThat(request.getEndpoint()).isEqualTo(OpensearchSecurityConfigSync.SECURITY_CONFIG_ENDPOINT);

        final JsonNode body = OBJECT_MAPPER.readTree(request.getBody().map(Body::bodyAsString).orElseThrow());
        assertThat(body.fieldNames()).toIterable().containsExactly("dynamic");
        assertThat(body.at("/dynamic/authc/jwt_auth_domain/http_authenticator/config/signing_key").asText())
                .isEqualTo(JWT_SECRET.getBase64Encoded());
        assertThat(body.at("/dynamic/authc/basic_internal_auth_domain/http_enabled").asBoolean()).isFalse();
    }

    @Test
    void synchronizesOnlyOncePerProcessStart() throws Exception {
        final OpenSearchGenericClient generic = adminClient(200);
        when(process.isManagerNode()).thenReturn(true);

        becomeAvailable();
        becomeAvailable();
        becomeAvailable();
        verify(generic, times(1)).execute(any());

        sync.transition(OpensearchEvent.PROCESS_STARTED, OpensearchState.AVAILABLE, OpensearchState.STARTING);
        becomeAvailable();
        becomeAvailable();
        verify(generic, times(2)).execute(any());
    }

    @Test
    void synchronizesOnceNodeBecomesManager() throws Exception {
        final OpenSearchGenericClient generic = adminClient(200);
        when(process.isManagerNode()).thenReturn(false);

        becomeAvailable();
        verify(generic, never()).execute(any());

        when(process.isManagerNode()).thenReturn(true);
        becomeAvailable();
        verify(generic, times(1)).execute(any());
    }

    @Test
    void retriesAfterFailure() throws Exception {
        final OpenSearchGenericClient generic = adminClient(403);
        when(process.isManagerNode()).thenReturn(true);

        becomeAvailable();
        becomeAvailable();
        verify(generic, times(2)).execute(any());
    }

    @Test
    void ignoresOtherStates() throws Exception {
        final OpenSearchGenericClient generic = adminClient(200);
        when(process.isManagerNode()).thenReturn(true);

        sync.transition(OpensearchEvent.PROCESS_STARTED, OpensearchState.PREPARED, OpensearchState.STARTING);
        verify(generic, never()).execute(any());
    }

    @Test
    void doesNothingWithoutSecurity() {
        when(process.createAdminClient()).thenReturn(Optional.empty());
        when(process.isManagerNode()).thenReturn(true);

        becomeAvailable();
        becomeAvailable();
        verify(process, times(1)).createAdminClient();
    }

    @Test
    void createsAndClosesClientForEachAttempt() throws Exception {
        adminClient(403);
        when(process.isManagerNode()).thenReturn(true);

        becomeAvailable();
        becomeAvailable();
        verify(process, times(2)).createAdminClient();
        verify(client, times(2)).close();
    }

    @Test
    void doesNotCreateClientOnOtherNodes() {
        when(process.isManagerNode()).thenReturn(false);

        becomeAvailable();
        verify(process, never()).createAdminClient();
    }

    private void becomeAvailable() {
        sync.transition(OpensearchEvent.HEALTH_CHECK_OK, OpensearchState.AVAILABLE, OpensearchState.AVAILABLE);
    }

    private OpenSearchGenericClient adminClient(int responseStatus) throws IOException {
        final Response response = mock(Response.class);
        when(response.getStatus()).thenReturn(responseStatus);
        when(response.getBody()).thenReturn(Optional.empty());
        final OpenSearchGenericClient generic = mock(OpenSearchGenericClient.class);
        when(generic.execute(any())).thenReturn(response);
        final OpenSearchClient sync = mock(OpenSearchClient.class);
        when(sync.generic()).thenReturn(generic);
        client = mock(OfficialOpensearchClient.class);
        when(client.sync()).thenReturn(sync);
        when(process.createAdminClient()).thenReturn(Optional.of(client));
        return generic;
    }
}
