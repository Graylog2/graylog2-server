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
package org.graylog2.cluster.nodes;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.google.auto.value.AutoValue;
import jakarta.annotation.Nullable;
import org.graylog2.database.DbEntity;
import org.graylog2.plugin.lifecycles.Lifecycle;
import org.graylog2.plugin.lifecycles.LoadBalancerStatus;

import java.util.Map;
import java.util.Optional;

import static org.graylog2.cluster.nodes.ServerNodeDto.FIELD_IS_DRAINING;
import static org.graylog2.cluster.nodes.ServerNodeDto.FIELD_IS_PROCESSING;
import static org.graylog2.shared.security.EntityPermissionsUtils.ID_FIELD;

@AutoValue
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonSerialize(as = ServerNodeDto.class)
@JsonDeserialize(builder = ServerNodeDto.Builder.class)
@DbEntity(collection = ServerNodeDto.COLLECTION_NAME, titleField = NodeDto.FIELD_NODE_ID,
          readableFields = {ID_FIELD, "node_id", "hostname", "transport_address", "is_leader", "last_seen",
                  FIELD_IS_PROCESSING, FIELD_IS_DRAINING})
public abstract class ServerNodeDto extends NodeDto {

    public static final String COLLECTION_NAME = "nodes";

    public static final String FIELD_IS_PROCESSING = "is_processing";
    public static final String FIELD_IS_DRAINING = "is_draining";
    public static final String FIELD_LOAD_BALANCER_STATUS = "lb_status";
    public static final String FIELD_LIFECYCLE = "lifecycle";
    public static final String FIELD_VERSION = "version";

    @JsonProperty(FIELD_IS_PROCESSING)
    public abstract boolean isProcessing();

    /**
     * Whether the node is in drain mode. Usually the lifecycle is then {@link Lifecycle#DRAINING}, but it stays
     * {@link Lifecycle#PAUSED} while message processing is paused.
     */
    @JsonProperty(FIELD_IS_DRAINING)
    public abstract boolean isDraining();

    @Nullable
    @JsonProperty(FIELD_LOAD_BALANCER_STATUS)
    public LoadBalancerStatus getLoadBalancerStatus() {
        if (isDraining()) {
            return LoadBalancerStatus.DEAD;
        }
        return Optional.ofNullable(getLifecycle())
                .map(Lifecycle::getLoadbalancerStatus)
                .orElse(null);
    }

    @Nullable
    @JsonProperty(FIELD_LIFECYCLE)
    public abstract Lifecycle getLifecycle();

    @Nullable
    @JsonProperty(FIELD_VERSION)
    public abstract String getVersion();

    public abstract Builder toBuilder();

    @Override
    public Map<String, Object> toEntityParameters() {
        final Map<String, Object> entityParameters = super.toEntityParameters();
        entityParameters.put(FIELD_IS_PROCESSING, isProcessing());
        entityParameters.put(FIELD_IS_DRAINING, isDraining());
        if(getLifecycle() != null) {
            entityParameters.put(FIELD_LIFECYCLE, getLifecycle().name());
        }
        if(getVersion() != null) {
            entityParameters.put(FIELD_VERSION, getVersion());
        }
        return entityParameters;
    }

    @AutoValue.Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public abstract static class Builder extends NodeDto.Builder<Builder> {

        @JsonProperty(FIELD_IS_PROCESSING)
        public abstract ServerNodeDto.Builder setProcessing(boolean isProcessing);

        @JsonProperty(FIELD_IS_DRAINING)
        public abstract Builder setDraining(boolean isDraining);

        @JsonProperty(FIELD_LIFECYCLE)
        public abstract Builder setLifecycle(@Nullable Lifecycle lifecycle);

        @JsonProperty(FIELD_VERSION)
        public abstract Builder setVersion(@Nullable String version);

        @JsonCreator
        public static Builder builder() {
            return new AutoValue_ServerNodeDto.Builder()
                    .setProcessing(false)
                    .setDraining(false);
        }

        public abstract ServerNodeDto build();
    }
}
