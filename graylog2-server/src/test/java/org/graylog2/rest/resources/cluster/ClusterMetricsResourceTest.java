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
package org.graylog2.rest.resources.cluster;

import org.graylog2.shared.rest.resources.ProxiedResource.CallResult;
import org.graylog2.shared.rest.resources.ProxiedResource.NodeResponse;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

class ClusterMetricsResourceTest {

    @Test
    void keepsNodesWhoseCallFailedAsUnavailable() {
        final Map<String, Optional<String>> metrics = ClusterMetricsResource.responsesOfAllNodes(Map.of(
                "node-a", CallResult.success(NodeResponse.create(true, 200, "metrics", null)),
                "node-b", CallResult.error("Read timed out")));

        assertThat(metrics).containsOnly(entry("node-a", Optional.of("metrics")), entry("node-b", Optional.empty()));
    }
}
