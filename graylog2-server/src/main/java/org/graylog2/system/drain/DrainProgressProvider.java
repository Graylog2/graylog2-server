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

import java.util.List;

/**
 * Reports the work a node still has to finish before it is drained, e.g. the messages left in a journal. A node is
 * drained once its inputs are stopped and every provider reports nothing pending.
 * <p>
 * Plugins that keep messages in their own journals should add a provider with
 * {@link org.graylog2.plugin.inject.Graylog2Module#drainProgressProviderBinder()}, otherwise a node may count as
 * drained and be shut down while their journals still hold messages. Outputs with their own journal can implement
 * this interface instead, see {@link OutputDrainProgressProvider}.
 */
public interface DrainProgressProvider {
    /**
     * Returns the work this provider is still waiting for, with one entry per journal, buffer or scheduler. An entry
     * with nothing pending should still be returned, so that the drain status shows what was checked.
     * <p>
     * Called for every drain status request, also on nodes that are not draining, so it must be cheap and must not
     * block.
     */
    List<PendingWork> pendingWork();
}
