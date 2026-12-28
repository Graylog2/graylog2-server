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
package org.graylog.inputs.agenticai;

import com.codahale.metrics.MetricRegistry;
import com.google.inject.assistedinject.Assisted;
import jakarta.inject.Inject;
import org.graylog.inputs.agenticai.codec.AgenticAIOtelCodec;
import org.graylog.inputs.otel.transport.OTelGrpcTransport;
import org.graylog2.plugin.LocalMetricRegistry;
import org.graylog2.plugin.ServerStatus;
import org.graylog2.plugin.configuration.Configuration;
import org.graylog2.plugin.configuration.ConfigurationException;
import org.graylog2.plugin.inputs.MessageInput;
import org.graylog2.plugin.inputs.annotations.ConfigClass;
import org.graylog2.plugin.inputs.annotations.FactoryClass;

/**
 * The OpenTelemetry gRPC input for the logs of AI coding agents.
 */
public class AgenticAIOtelGrpcInput extends MessageInput {
    public static final String NAME = "Agentic AI (OpenTelemetry gRPC)";

    /**
     * Shown in the input form of both Agentic AI inputs.
     */
    static final String DESCRIPTION = "Receives the OpenTelemetry logs of AI coding agents. Supported agents: " +
            "Claude Code, Codex, GitHub Copilot and Ollama. Configure the agents' OTLP log exporter to send to " +
            "this input, preferably through their managed settings, and enable the telemetry the installed " +
            "Illuminate content needs. Traces and metrics are not accepted.";

    @Inject
    public AgenticAIOtelGrpcInput(MetricRegistry metricRegistry,
                                  @Assisted Configuration configuration,
                                  OTelGrpcTransport transport,
                                  LocalMetricRegistry localRegistry,
                                  AgenticAIOtelCodec codec,
                                  Config config,
                                  Descriptor descriptor,
                                  ServerStatus serverStatus) {
        super(metricRegistry, configuration, transport, localRegistry, codec, config, descriptor, serverStatus);
    }

    @Override
    public void checkConfiguration() throws ConfigurationException {
        super.checkConfiguration();
        AgenticAIOtelCodec.checkConfiguration(getConfiguration());
        OTelGrpcTransport.checkTlsConfiguration(getConfiguration());
    }

    @FactoryClass
    public interface Factory extends MessageInput.Factory<AgenticAIOtelGrpcInput> {
        @Override
        AgenticAIOtelGrpcInput create(Configuration configuration);

        @Override
        AgenticAIOtelGrpcInput.Config getConfig();

        @Override
        AgenticAIOtelGrpcInput.Descriptor getDescriptor();
    }

    public static class Descriptor extends MessageInput.Descriptor {
        public Descriptor() {
            super(NAME, false, "");
        }

        @Override
        public String getDescription() {
            return DESCRIPTION;
        }
    }

    @ConfigClass
    public static class Config extends MessageInput.Config {

        @Inject
        public Config(OTelGrpcTransport.Factory transport, AgenticAIOtelCodec.Factory codec) {
            super(transport.getConfig(), codec.getConfig());
        }
    }
}
