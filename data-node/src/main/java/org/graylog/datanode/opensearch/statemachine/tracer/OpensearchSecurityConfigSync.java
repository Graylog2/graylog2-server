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

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.inject.Inject;
import org.graylog.datanode.Configuration;
import org.graylog.datanode.opensearch.OpensearchProcess;
import org.graylog.datanode.opensearch.statemachine.OpensearchEvent;
import org.graylog.datanode.opensearch.statemachine.OpensearchState;
import org.graylog.datanode.process.configuration.files.OpensearchSecurityConfigurationFile;
import org.graylog.datanode.process.statemachine.tracer.StateMachineTracer;
import org.graylog.storage.opensearch3.OfficialOpensearchClient;
import org.graylog2.security.JwtSecret;
import org.opensearch.client.opensearch.generic.Body;
import org.opensearch.client.opensearch.generic.Request;
import org.opensearch.client.opensearch.generic.Requests;
import org.opensearch.client.opensearch.generic.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Opensearch reads the security config.yml only once, when the security index is initialized. Later changes of the
 * file (e.g. a new JWT signing key) or a security index taken over from a previous opensearch installation
 * (e.g. with basic auth enabled) would otherwise never be fixed. This tracer overwrites the security configuration
 * in the index with the content of the file, once per opensearch process start, from the cluster manager node.
 * <p>
 * The whole configuration is replaced, without comparing it to the current state first. The security plugin fills
 * in defaults for everything missing in the file, so a reliable comparison isn't possible. The update causes a
 * security configuration reload on all nodes, which is cheap and happens only once per manager process start.
 * <p>
 * Only the config.yml is synchronized. Other security configuration types, like roles mapping, are modified at
 * runtime and must not be overwritten.
 */
public class OpensearchSecurityConfigSync implements StateMachineTracer<OpensearchState, OpensearchEvent> {

    private static final Logger LOG = LoggerFactory.getLogger(OpensearchSecurityConfigSync.class);

    static final String SECURITY_CONFIG_ENDPOINT = "/_plugins/_security/api/securityconfig/config";

    private final OpensearchProcess process;
    private final JwtSecret jwtSecret;
    private final Configuration configuration;
    private final ObjectMapper objectMapper;

    /**
     * Reset with each process start, the AVAILABLE state is re-entered with every successful health check.
     */
    private final AtomicBoolean synchronizedProcess = new AtomicBoolean(false);

    @Inject
    public OpensearchSecurityConfigSync(OpensearchProcess process, JwtSecret jwtSecret, Configuration configuration, ObjectMapper objectMapper) {
        this.process = process;
        this.jwtSecret = jwtSecret;
        this.configuration = configuration;
        this.objectMapper = objectMapper;
    }

    @Override
    public void trigger(OpensearchEvent trigger) {
    }

    @Override
    public void transition(OpensearchEvent trigger, OpensearchState source, OpensearchState destination) {
        if (destination == OpensearchState.STARTING) {
            synchronizedProcess.set(false);
        }
        // not a manager now doesn't mean never, the manager may change later or not be elected yet
        if (destination == OpensearchState.AVAILABLE && !synchronizedProcess.get() && process.isManagerNode()) {
            synchronize();
        }
    }

    private void synchronize() {
        try {
            final Optional<OfficialOpensearchClient> adminClient = process.createAdminClient();
            if (adminClient.isEmpty()) {
                // opensearch runs without security, there is nothing to synchronize
                synchronizedProcess.set(true);
                return;
            }
            final OfficialOpensearchClient client = adminClient.get();
            try {
                updateSecurityConfig(client);
            } finally {
                client.close();
            }
            synchronizedProcess.set(true);
            LOG.info("Opensearch security configuration updated from the configuration file");
        } catch (Exception e) {
            // The next AVAILABLE health-check reentry retries. Don't rethrow - this shouldn't be treated
            // as an opensearch process health failure.
            LOG.error("Failed to update opensearch security configuration, will retry", e);
        }
    }

    private void updateSecurityConfig(OfficialOpensearchClient client) throws IOException {
        final Map<String, Object> securityConfig = new OpensearchSecurityConfigurationFile(jwtSecret, configuration.getIndexerJwtAuthTokenClockSkewTolerance()).configuration();
        // the endpoint expects only the content of the "config" section, which is the "dynamic" object
        final String body = objectMapper.writeValueAsString(securityConfig.get("config"));

        final Request request = Requests.builder()
                .method("PUT")
                .endpoint(SECURITY_CONFIG_ENDPOINT)
                .json(body)
                .build();

        try (Response response = client.sync().generic().execute(request)) {
            if (response.getStatus() >= 300) {
                final String responseBody = response.getBody().map(Body::bodyAsString).orElse("");
                throw new IllegalStateException(f("Unexpected response status %d: %s", response.getStatus(), responseBody));
            }
        }
    }
}
