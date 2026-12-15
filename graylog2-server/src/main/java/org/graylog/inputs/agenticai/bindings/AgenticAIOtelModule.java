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
package org.graylog.inputs.agenticai.bindings;

import org.graylog.inputs.agenticai.AgenticAIOtelGrpcInput;
import org.graylog.inputs.agenticai.AgenticAIOtelHttpInput;
import org.graylog.inputs.agenticai.codec.AgenticAIOtelCodec;
import org.graylog2.plugin.PluginModule;

public class AgenticAIOtelModule extends PluginModule {
    @Override
    protected void configure() {
        // The transports and the OTLP logs service are registered by the OTelModule.
        addMessageInput(AgenticAIOtelGrpcInput.class);
        addMessageInput(AgenticAIOtelHttpInput.class);
        addCodec(AgenticAIOtelCodec.NAME, AgenticAIOtelCodec.class);
    }
}
