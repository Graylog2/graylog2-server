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

import com.google.inject.Scopes;
import org.graylog2.plugin.inject.Graylog2Module;

public class NodeDrainModule extends Graylog2Module {
    @Override
    protected void configure() {
        bind(NodeDrainService.class).in(Scopes.SINGLETON);
        // Providers are asked in binding order. Bind them in pipeline order, so that messages moving from the output
        // buffer to an output while the drain status is collected are counted by the output.
        drainProgressProviderBinder().addBinding().to(MessageProcessingDrainProgressProvider.class);
        drainProgressProviderBinder().addBinding().to(OutputDrainProgressProvider.class);
        // Usually empty, see the implementations of DrainableInput.
        drainableInputBinder();
    }
}
