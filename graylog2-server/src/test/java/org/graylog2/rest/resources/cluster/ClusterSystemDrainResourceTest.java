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

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ws.rs.WebApplicationException;
import okhttp3.MediaType;
import okhttp3.ResponseBody;
import org.graylog2.plugin.lifecycles.Lifecycle;
import org.graylog2.plugin.lifecycles.LoadBalancerStatus;
import org.graylog2.system.drain.DrainStatus;
import org.junit.jupiter.api.Test;
import retrofit2.Response;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClusterSystemDrainResourceTest {
    private static final MediaType JSON = MediaType.get("application/json");

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void returnsTheStatusOfTheTargetNode() throws Exception {
        final DrainStatus status = new DrainStatus(true, null, false, Lifecycle.DRAINING, LoadBalancerStatus.DEAD, true,
                false, 0, List.of());

        assertThat(ClusterSystemDrainResource.unwrap(objectMapper, "node", Response.success(status))).isSameAs(status);
    }

    @Test
    void passesOnTheErrorOfTheTargetNode() {
        final Response<DrainStatus> response = Response.error(409, ResponseBody.create(
                "{\"type\":\"ApiError\",\"message\":\"Node cannot be drained in lifecycle Starting\"}", JSON));

        assertThatThrownBy(() -> ClusterSystemDrainResource.unwrap(objectMapper, "node", response))
                .isInstanceOfSatisfying(WebApplicationException.class, e -> {
                    assertThat(e.getResponse().getStatus()).isEqualTo(409);
                    assertThat(e.getMessage())
                            .isEqualTo("Drain request to node node failed: Node cannot be drained in lifecycle Starting");
                });
    }

    @Test
    void reportsServerErrorsOfTheTargetNodeAsBadGateway() {
        final Response<DrainStatus> response = Response.error(500, ResponseBody.create("not json", JSON));

        assertThatThrownBy(() -> ClusterSystemDrainResource.unwrap(objectMapper, "node", response))
                .isInstanceOfSatisfying(WebApplicationException.class,
                        e -> assertThat(e.getResponse().getStatus()).isEqualTo(502));
    }
}
