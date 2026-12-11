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
package org.graylog2.rest.resources.system;

import com.codahale.metrics.annotation.Timed;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.inject.Inject;
import jakarta.ws.rs.ClientErrorException;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.apache.shiro.authz.annotation.RequiresAuthentication;
import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.graylog2.audit.AuditEventTypes;
import org.graylog2.audit.jersey.AuditEvent;
import org.graylog2.shared.rest.resources.RestResource;
import org.graylog2.shared.security.RestPermissions;
import org.graylog2.system.drain.DrainStatus;
import org.graylog2.system.drain.NodeDrainService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RequiresAuthentication
@Tag(name = "System/Drain", description = "Drain mode of this node")
@Path("/system/drain")
@Produces(MediaType.APPLICATION_JSON)
public class SystemDrainResource extends RestResource {
    private static final Logger LOG = LoggerFactory.getLogger(SystemDrainResource.class);

    private final NodeDrainService nodeDrainService;

    @Inject
    public SystemDrainResource(NodeDrainService nodeDrainService) {
        this.nodeDrainService = nodeDrainService;
    }

    @GET
    @Timed
    @Operation(summary = "Get the drain status of this node",
               description = "The node is drained, and can be shut down without losing messages, when \"drained\" is true.")
    @RequiresPermissions(RestPermissions.NODE_DRAIN)
    public DrainStatus status() {
        return nodeDrainService.status();
    }

    @POST
    @Timed
    @Operation(summary = "Start draining this node",
               description = "The node reports itself DEAD to load balancers, stops its inputs after the load " +
                       "balancer recognition period, takes no new scheduler jobs and keeps processing the messages " +
                       "in its journals. Drain mode lasts until the node is shut down. Starting it again on a " +
                       "draining node changes nothing.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "202", description = "The node is draining",
                         content = @Content(schema = @Schema(implementation = DrainStatus.class))),
            @ApiResponse(responseCode = "409", description = "The node cannot be drained, e.g. because it is still starting or shutting down")
    })
    @RequiresPermissions(RestPermissions.NODE_DRAIN)
    @AuditEvent(type = AuditEventTypes.NODE_DRAIN_INITIATE)
    public Response startDraining() {
        try {
            if (nodeDrainService.startDraining()) {
                LOG.info("Started drain mode - triggered by REST call.");
            }
        } catch (IllegalStateException e) {
            throw new ClientErrorException(e.getMessage(), Response.Status.CONFLICT);
        }
        return Response.accepted(nodeDrainService.status()).build();
    }
}
