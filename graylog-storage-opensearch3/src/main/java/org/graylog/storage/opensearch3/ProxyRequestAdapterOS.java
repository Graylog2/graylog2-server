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
package org.graylog.storage.opensearch3;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Ticker;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.google.common.cache.RemovalListener;
import jakarta.annotation.Nonnull;
import jakarta.inject.Inject;
import org.apache.commons.lang3.StringUtils;
import org.graylog2.cluster.nodes.DataNodeDto;
import org.graylog2.indexer.datanode.ProxyRequestAdapter;
import org.graylog2.rest.resources.datanodes.DatanodeResolver;
import org.opensearch.client.opensearch.generic.Body;
import org.opensearch.client.opensearch.generic.Request;
import org.opensearch.client.opensearch.generic.Requests;
import org.opensearch.client.opensearch.generic.Response;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

public class ProxyRequestAdapterOS implements ProxyRequestAdapter {

    public static final String APPLICATION_JSON = "application/json";
    public static final String CONTENT_TYPE_HEADER = "content-type";

    // Cached clients are closed when they expire after being idle, so the graceful TLS shutdown
    // (which blocks for seconds when the server never answers close_notify, see
    // https://github.com/Graylog2/graylog2-server/issues/28585) never happens on the request path.
    @VisibleForTesting
    static final long CLIENT_IDLE_TIMEOUT_MINUTES = 5;
    @VisibleForTesting
    static final int MAX_CACHED_CLIENTS = 100;

    private final OfficialOpensearchClientProvider clientProvider;
    private final DatanodeResolver datanodeResolver;
    private final Cache<URI, OfficialOpensearchClient> clients;

    @Inject
    public ProxyRequestAdapterOS(OfficialOpensearchClientProvider clientProvider, DatanodeResolver datanodeResolver) {
        this(clientProvider, datanodeResolver, Ticker.systemTicker(), defaultCloseExecutor());
    }

    @VisibleForTesting
    ProxyRequestAdapterOS(OfficialOpensearchClientProvider clientProvider,
                          DatanodeResolver datanodeResolver,
                          Ticker ticker,
                          Executor closeExecutor) {
        this.clientProvider = clientProvider;
        this.datanodeResolver = datanodeResolver;
        this.clients = CacheBuilder.newBuilder()
                .concurrencyLevel(1)
                .expireAfterAccess(CLIENT_IDLE_TIMEOUT_MINUTES, TimeUnit.MINUTES)
                .maximumSize(MAX_CACHED_CLIENTS)
                .ticker(ticker)
                .removalListener((RemovalListener<URI, OfficialOpensearchClient>) notification -> {
                    final OfficialOpensearchClient client = notification.getValue();
                    if (client != null) {
                        // Closing gracefully can block for seconds; never do it inline.
                        closeExecutor.execute(client::close);
                    }
                })
                .build();
    }

    @Override
    public ProxyResponse request(ProxyRequest request) throws IOException {
        final Request req = Requests.builder()
                .method(request.method())
                .endpoint(request.path())
                .query(queryParams(request))
                .body(Body.from(request.body(), APPLICATION_JSON))
                .build();

        final OfficialOpensearchClient client = clientFor(request);
        return client.sync(c -> {
            try (final org.opensearch.client.opensearch.generic.Response response = c.generic().execute(req)) {
                final InputStream body = response.getBody().map(Body::body).orElseGet(InputStream::nullInputStream);
                final String contentType = getContentType(response);
                return new ProxyResponse(response.getStatus(), body, contentType);
            }
        }, "failed to trigger opensearch request");
    }

    private OfficialOpensearchClient clientFor(ProxyRequest request) {
        final URI opensearchAddress = datanodeResolver.findByHostname(request.hostname()).map(DataNodeDto::getTransportAddress)
                .filter(StringUtils::isNotBlank)
                .map(URI::create)
                .orElseThrow(() -> new IllegalStateException("No datanode found matching name " + request.hostname()));
        try {
            return clients.get(opensearchAddress, () -> clientProvider.buildClient(Collections.singletonList(opensearchAddress)));
        } catch (ExecutionException e) {
            throw new IllegalStateException("Failed to build OpenSearch client for " + opensearchAddress, e.getCause());
        }
    }

    @Nonnull
    private static Map<String, String> queryParams(ProxyRequest request) {
        return request.queryParameters()
                .entrySet()
                .stream()
                .map(entry -> Map.entry(entry.getKey(), String.join(",", entry.getValue())))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    @Nonnull
    private static String getContentType(Response response) {
        return response.getHeaders()
                .stream()
                .filter(h -> h.getKey().equalsIgnoreCase(CONTENT_TYPE_HEADER))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(APPLICATION_JSON);
    }

    private static Executor defaultCloseExecutor() {
        return Executors.newSingleThreadExecutor(r -> {
            final Thread t = new Thread(r, "datanode-proxy-opensearch-client-close");
            t.setDaemon(true);
            return t;
        });
    }
}
