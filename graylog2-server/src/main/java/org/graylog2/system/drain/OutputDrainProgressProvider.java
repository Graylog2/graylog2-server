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

import jakarta.inject.Inject;
import org.graylog2.outputs.OutputRegistry;

import java.util.Collection;
import java.util.List;

/**
 * Reports the pending work of the outputs running on this node. Outputs that keep messages in their own journal or
 * buffer, so that they can still be lost after the message journal has been processed, implement
 * {@link DrainProgressProvider} to be included.
 */
public class OutputDrainProgressProvider implements DrainProgressProvider {
    private final OutputRegistry outputRegistry;

    @Inject
    public OutputDrainProgressProvider(OutputRegistry outputRegistry) {
        this.outputRegistry = outputRegistry;
    }

    @Override
    public List<PendingWork> pendingWork() {
        return outputRegistry.getMessageOutputs().stream()
                .filter(DrainProgressProvider.class::isInstance)
                .map(DrainProgressProvider.class::cast)
                .map(DrainProgressProvider::pendingWork)
                .flatMap(Collection::stream)
                .toList();
    }
}
