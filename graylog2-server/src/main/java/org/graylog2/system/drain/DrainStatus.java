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
package org.graylog2.system.drain;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;
import org.graylog2.plugin.lifecycles.Lifecycle;
import org.graylog2.plugin.lifecycles.LoadBalancerStatus;
import org.joda.time.DateTime;

import java.util.List;

/**
 * The drain progress of a single Graylog server node.
 */
public record DrainStatus(
        @Schema(description = "Whether the node is in drain mode")
        @JsonProperty("draining") boolean draining,
        @Schema(description = "When drain mode was started, if the node is draining")
        @JsonProperty("draining_since") @Nullable DateTime drainingSince,
        @Schema(description = "Whether the node is draining and has no work left, so it can be shut down without losing messages")
        @JsonProperty("drained") boolean drained,
        @JsonProperty("lifecycle") Lifecycle lifecycle,
        @JsonProperty("load_balancer_status") LoadBalancerStatus loadBalancerStatus,
        @Schema(description = "Whether message processing is running; a node cannot drain its journals while processing is paused")
        @JsonProperty("is_processing") boolean isProcessing,
        @Schema(description = "Whether the inputs of the draining node have been stopped. Inputs are stopped after the load balancer recognition period.")
        @JsonProperty("inputs_stopped") boolean inputsStopped,
        @Schema(description = "Number of inputs that are being launched, or are starting, running or stopping on this node")
        @JsonProperty("running_inputs") int runningInputs,
        @Schema(description = "The work the node still has to finish, e.g. messages in journals")
        @JsonProperty("pending_work") List<PendingWork> pendingWork) {
}
