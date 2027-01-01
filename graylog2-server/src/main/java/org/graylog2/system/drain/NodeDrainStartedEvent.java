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

import org.joda.time.DateTime;

/**
 * Posted on the server event bus when this node starts draining, see
 * {@link org.graylog2.plugin.ServerStatus#startDraining()}.
 * <p>
 * Unlike the {@link org.graylog2.plugin.lifecycles.Lifecycle#DRAINING} lifecycle event, it is also posted while message
 * processing is paused: the lifecycle then stays {@link org.graylog2.plugin.lifecycles.Lifecycle#PAUSED}, but the node
 * is DEAD for load balancers from now on.
 *
 * @param drainingSince when the node started draining
 */
public record NodeDrainStartedEvent(DateTime drainingSince) {
}
