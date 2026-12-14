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

import com.codahale.metrics.annotation.Timed;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.annotations.VisibleForTesting;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import okhttp3.ResponseBody;
import org.apache.shiro.authz.annotation.RequiresAuthentication;
import org.graylog2.audit.jersey.NoAuditEvent;
import org.graylog2.cluster.Node;
import org.graylog2.cluster.NodeNotFoundException;
import org.graylog2.cluster.NodeService;
import org.graylog2.rest.RemoteInterfaceProvider;
import org.graylog2.rest.resources.system.RemoteSystemDrainResource;
import org.graylog2.shared.rest.resources.ProxiedResource;
import org.graylog2.system.drain.DrainStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.concurrent.ExecutorService;

import static jakarta.ws.rs.core.Response.Status.BAD_GATEWAY;
import static org.graylog2.shared.utilities.StringUtils.f;

@RequiresAuthentication
@Tag(name = "Cluster/Drain", description = "Drain mode of Graylog server nodes")
@Path("/cluster/{nodeId}/drain")
@Produces(MediaType.APPLICATION_JSON)
public class ClusterSystemDrainResource extends ProxiedResource {
    private static final Logger LOG = LoggerFactory.getLogger(ClusterSystemDrainResource.class);

    private final ObjectMapper objectMapper;

    @Inject
    public ClusterSystemDrainResource(NodeService nodeService,
                                      RemoteInterfaceProvider remoteInterfaceProvider,
                                      @Context HttpHeaders httpHeaders,
                                      @Named("proxiedRequestsExecutorService") ExecutorService executorService,
                                      ObjectMapper objectMapper) {
        super(httpHeaders, nodeService, remoteInterfaceProvider, executorService);
        this.objectMapper = objectMapper;
    }

    @GET
    @Timed
    @Operation(summary = "Get the drain status of a node",
               description = "The node is drained, and can be shut down without losing messages, when \"drained\" is true.")
    public DrainStatus status(@Parameter(name = "nodeId", description = "The id of the node.", required = true)
                              @PathParam("nodeId") String nodeId) throws IOException, NodeNotFoundException {
        return unwrap(nodeId, remoteSystemDrainResource(nodeId).status().execute());
    }

    @POST
    @Timed
    @Operation(summary = "Start draining a node",
               description = "The node reports itself DEAD to load balancers, stops its inputs, takes no new " +
                       "scheduler jobs and keeps processing the messages in its journals. Drain mode lasts until " +
                       "the node is shut down.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "202", description = "The node is draining",
                         content = @Content(schema = @Schema(implementation = DrainStatus.class))),
            @ApiResponse(responseCode = "409", description = "The node cannot be drained, e.g. because it is still starting or shutting down")
    })
    @NoAuditEvent("proxy resource, audit event will be emitted on target node")
    public Response startDraining(@Parameter(name = "nodeId", description = "The id of the node to drain.", required = true)
                                  @PathParam("nodeId") String nodeId) throws IOException, NodeNotFoundException {
        final DrainStatus status = unwrap(nodeId, remoteSystemDrainResource(nodeId).startDraining().execute());
        return Response.accepted(status).build();
    }

    private RemoteSystemDrainResource remoteSystemDrainResource(String nodeId) throws NodeNotFoundException {
        final Node targetNode = nodeService.byNodeId(nodeId);
        return remoteInterfaceProvider.get(targetNode, getAuthenticationToken(), RemoteSystemDrainResource.class);
    }

    private DrainStatus unwrap(String nodeId, retrofit2.Response<DrainStatus> response) throws IOException {
        return unwrap(objectMapper, nodeId, response);
    }

    @VisibleForTesting
    static DrainStatus unwrap(ObjectMapper objectMapper, String nodeId, retrofit2.Response<DrainStatus> response) throws IOException {
        if (response.isSuccessful()) {
            return response.body();
        }
        final String reason = errorMessage(objectMapper, response);
        LOG.warn("Drain request to node {} failed: {} {}", nodeId, response.code(), reason);
        final String message = f("Drain request to node %s failed: %s", nodeId, reason);
        // Client errors of the target node, like a missing permission or a node that cannot be drained, are passed on.
        if (response.code() >= 400 && response.code() < 500) {
            throw new WebApplicationException(message, response.code());
        }
        throw new WebApplicationException(message, BAD_GATEWAY);
    }

    /**
     * Returns the message of the target node's error, e.g. why the node cannot be drained, or the HTTP reason phrase if
     * the error has none.
     */
    private static String errorMessage(ObjectMapper objectMapper, retrofit2.Response<?> response) throws IOException {
        try (final ResponseBody errorBody = response.errorBody()) {
            if (errorBody != null) {
                final JsonNode message = objectMapper.readTree(errorBody.string()).path("message");
                if (message.isTextual() && !message.asText().isBlank()) {
                    return message.asText();
                }
            }
        } catch (JsonProcessingException e) {
            LOG.debug("Could not read the error of the drain request", e);
        }
        return response.message();
    }
}
