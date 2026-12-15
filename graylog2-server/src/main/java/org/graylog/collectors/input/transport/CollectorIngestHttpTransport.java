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
package org.graylog.collectors.input.transport;

import com.google.inject.assistedinject.Assisted;
import com.google.inject.assistedinject.AssistedInject;
import io.netty.buffer.PooledByteBufAllocator;
import io.netty.channel.ChannelHandler;
import io.netty.channel.EventLoopGroup;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.graylog.collectors.CollectorCaService;
import org.graylog.collectors.CollectorTLSUtils;
import org.graylog.collectors.CollectorsConfigService;
import org.graylog.inputs.otel.transport.OtlpHttpUtils;
import org.graylog2.configuration.TLSProtocolsConfiguration;
import org.graylog2.inputs.transports.AbstractHttpTransport;
import org.graylog2.inputs.transports.NettyTransportConfiguration;
import org.graylog2.inputs.transports.netty.EventLoopGroupFactory;
import org.graylog2.plugin.LocalMetricRegistry;
import org.graylog2.plugin.configuration.Configuration;
import org.graylog2.plugin.configuration.ConfigurationRequest;
import org.graylog2.plugin.configuration.fields.BooleanField;
import org.graylog2.plugin.configuration.fields.ConfigurationField;
import org.graylog2.plugin.configuration.fields.NumberField;
import org.graylog2.plugin.inputs.MessageInput;
import org.graylog2.plugin.inputs.annotations.ConfigClass;
import org.graylog2.plugin.inputs.annotations.FactoryClass;
import org.graylog2.plugin.inputs.transports.Transport;
import org.graylog2.plugin.inputs.util.ThroughputCounter;
import org.graylog2.security.encryption.EncryptedValueService;
import org.graylog2.utilities.IpSubnet;

import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * An HTTP transport for collector-managed agents that auto-configures Ed25519 mTLS
 * using the OpAMP CA hierarchy. Overrides the TLS handler to use certificates from
 * {@link CollectorCaService} and adds {@link AgentCertChannelHandler} to extract the
 * agent identity from the client certificate on each connection.
 * <p>
 * The HTTP handler is replaced with {@link CollectorIngestHttpHandler} which enforces
 * agent identity presence and embeds the agent instance UID in journal records.
 */
public class CollectorIngestHttpTransport extends AbstractHttpTransport {
    public static final String NAME = "CollectorIngestHttpTransport";
    static final int DEFAULT_HTTP_PORT = 14401;

    /**
     * Forced idle connection timeout — deliberately not user-configurable, because connections must be
     * closed well before their fingerprint cache entry can expire. See {@code CertBindingResolver#IDLE_EXPIRY}
     */
    public static final Duration IDLE_WRITER_TIMEOUT = Duration.ofSeconds(60);

    private final CollectorTLSUtils tlsUtils;
    private final CollectorIngestHttpHandler.Factory httpHandlerFactory;

    @AssistedInject
    public CollectorIngestHttpTransport(@Assisted Configuration configuration,
                                        EventLoopGroup eventLoopGroup,
                                        EventLoopGroupFactory eventLoopGroupFactory,
                                        NettyTransportConfiguration nettyTransportConfiguration,
                                        ThroughputCounter throughputCounter,
                                        LocalMetricRegistry localMetricRegistry,
                                        TLSProtocolsConfiguration tlsConfiguration,
                                        @Named("trusted_proxies") Set<IpSubnet> trustedProxies,
                                        CollectorTLSUtils tlsUtils,
                                        EncryptedValueService encryptedValueService,
                                        CollectorIngestHttpHandler.Factory httpHandlerFactory) {
        super(withCustomDefaults(configuration), eventLoopGroup, eventLoopGroupFactory,
                nettyTransportConfiguration, throughputCounter, localMetricRegistry,
                tlsConfiguration, encryptedValueService, trustedProxies, OtlpHttpUtils.LOGS_PATH);
        this.tlsUtils = tlsUtils;
        this.httpHandlerFactory = httpHandlerFactory;
    }

    private static Configuration withCustomDefaults(Configuration userConfig) {
        final var merged = Optional.ofNullable(userConfig.getSource()).map(HashMap::new).orElse(new HashMap<>());
        merged.put(CK_TLS_ENABLE, true);
        merged.put(CK_TLS_CLIENT_AUTH, TLS_CLIENT_AUTH_REQUIRED);
        merged.put(CK_IDLE_WRITER_TIMEOUT, Math.toIntExact(IDLE_WRITER_TIMEOUT.toSeconds()));
        return new Configuration(merged);
    }

    @Override
    protected Callable<? extends ChannelHandler> createSslHandler(MessageInput input) {
        return () -> tlsUtils.newServerSslHandler(PooledByteBufAllocator.DEFAULT);
    }

    @Override
    protected String tlsLogDetails() {
        return f("key-exchange-groups=\"%s\"", String.join(",", CollectorTLSUtils.KEY_EXCHANGE_GROUPS));
    }

    @Override
    protected LinkedHashMap<String, Callable<? extends ChannelHandler>> getCustomChildChannelHandlers(MessageInput input) {
        final LinkedHashMap<String, Callable<? extends ChannelHandler>> handlers = new LinkedHashMap<>();

        // Add AgentCertChannelHandler first — it must fire on SslHandshakeCompletionEvent
        // which occurs after the TLS handler (added by the parent's getChildChannelHandlers)
        handlers.put("agent-cert-handler", AgentCertChannelHandler::new);

        // Add all parent custom handlers (HTTP decoder, decompressor, encoder, aggregator, etc.)
        handlers.putAll(super.getCustomChildChannelHandlers(input));

        // Replace the http-handler with the collector ingest variant that enforces agent identity.
        // Note: rawmessage-handler, codec-aggregator, and exception-logger are added downstream
        // by AbstractTcpTransport and are unreachable because CollectorIngestHttpHandler does not
        // fire messages downstream. These cannot be removed without overriding getChildChannelHandlers.
        handlers.replace("http-handler", () -> httpHandlerFactory.create(input));

        return handlers;
    }

    @FactoryClass
    public interface Factory extends Transport.Factory<CollectorIngestHttpTransport> {
        @Override
        CollectorIngestHttpTransport create(Configuration configuration);

        @Override
        CollectorIngestHttpTransport.Config getConfig();
    }

    @ConfigClass
    public static class Config extends AbstractHttpTransport.Config {
        private static final int DEFAULT_MAX_CHUNK_SIZE = 4 * 1024 * 1024;

        private static final Set<String> ALLOWED_FIELDS = Set.of(
                CK_BIND_ADDRESS,
                CK_PORT,
                CK_RECV_BUFFER_SIZE,
                CK_NUMBER_WORKER_THREADS,
                CK_MAX_CHUNK_SIZE,
                CK_TCP_KEEPALIVE
        );

        private final CollectorsConfigService collectorsConfigService;

        @Inject
        public Config(CollectorsConfigService collectorsConfigService) {
            this.collectorsConfigService = collectorsConfigService;
        }

        @Override
        public ConfigurationRequest getRequestedConfiguration() {
            final var config = new ConfigurationRequest();

            super.getRequestedConfiguration().getFields().values().stream()
                    .filter(field -> ALLOWED_FIELDS.contains(field.getName()))
                    .forEach(config::addField);

            config.addField(new NumberField(
                    CK_PORT,
                    "Port",
                    DEFAULT_HTTP_PORT,
                    portDescription(),
                    NumberField.Attribute.IS_PORT_NUMBER));
            config.addField(new NumberField(
                    CK_MAX_CHUNK_SIZE,
                    "Max. HTTP chunk size",
                    DEFAULT_MAX_CHUNK_SIZE,
                    "The maximum HTTP chunk size in bytes (e.g. length of HTTP request body)",
                    ConfigurationField.Optional.OPTIONAL));
            config.addField(new BooleanField(
                    CK_TCP_KEEPALIVE,
                    "TCP keepalive",
                    true,
                    "Enable TCP keepalive packets"
            ));

            return config;
        }

        private String portDescription() {
            return collectorsConfigService.get()
                    .map(c -> "Port to listen on. The collectors settings currently direct collectors to port "
                            + c.http().port() + ". If you use a different port, ensure the external port "
                            + "is routed correctly to this port.")
                    .orElse("Port to listen on. If this port differs from the port configured in the "
                            + "collectors settings, ensure the external port is routed correctly to this port.");
        }
    }
}
