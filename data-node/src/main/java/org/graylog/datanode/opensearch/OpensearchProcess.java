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
package org.graylog.datanode.opensearch;

import org.graylog.datanode.opensearch.configuration.OpensearchConfiguration;
import org.graylog.datanode.opensearch.statemachine.OpensearchEvent;
import org.graylog.datanode.opensearch.statemachine.OpensearchState;
import org.graylog.datanode.process.ManagableProcess;
import org.graylog.storage.opensearch3.OfficialOpensearchClient;

import java.net.URI;
import java.util.List;
import java.util.Optional;

public interface OpensearchProcess extends ManagableProcess<OpensearchConfiguration, OpensearchEvent, OpensearchState> {

    OpensearchInfo processInfo();

    Optional<OfficialOpensearchClient> openSearchClient();

    /**
     * Creates a new client authenticated with the current transport certificate of this node, which is registered
     * as an admin DN. Present only if opensearch runs with security enabled. Use it only for operations requiring
     * the admin identity, like modifications of the security configuration. The caller is responsible for closing
     * the client.
     */
    Optional<OfficialOpensearchClient> createAdminClient();
    List<String> stdOutLogs();
    List<String> stdErrLogs();

    Optional<URI> getOpensearchBaseUrl();
    String getOpensearchClusterUrl();
    String getDatanodeRestApiUrl();

    List<String> getOpensearchRoles();

    void remove();

    void reloadCertificates();

    void available();
    boolean isManagerNode();

    List<String> configurationWarnings();

    void removeConfiguration();
}
