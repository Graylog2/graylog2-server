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

import com.google.common.base.Ticker;
import jakarta.ws.rs.core.MultivaluedHashMap;
import org.graylog2.cluster.nodes.DataNodeDto;
import org.graylog2.indexer.datanode.ProxyRequestAdapter.ProxyRequest;
import org.graylog2.indexer.datanode.ProxyRequestAdapter.ProxyResponse;
import org.graylog2.rest.resources.datanodes.DatanodeResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProxyRequestAdapterOSTest {

    private final OfficialOpensearchClientProvider clientProvider = mock(OfficialOpensearchClientProvider.class);
    private final DatanodeResolver datanodeResolver = mock(DatanodeResolver.class);
    private final MutableTicker ticker = new MutableTicker();
    private final Executor directExecutor = Runnable::run;
    private ProxyRequestAdapterOS adapter;

    @BeforeEach
    void setUp() {
        adapter = new ProxyRequestAdapterOS(clientProvider, datanodeResolver, ticker, directExecutor);
    }

    @Test
    void reusesOneClientPerDatanode() throws Exception {
        final OfficialOpensearchClient client = stubClient(succeedingClient());
        stubDatanode("node1", "https://node1:9200");

        adapter.request(proxyRequest("node1"));
        adapter.request(proxyRequest("node1"));

        verify(clientProvider, times(1)).buildClient(List.of(URI.create("https://node1:9200")));
        verify(client, times(2)).sync(any(), anyString());
        verify(client, never()).close();
    }

    @Test
    void buildsSeparateClientsForSeparateDatanodes() throws Exception {
        stubClient(succeedingClient());
        stubDatanode("node1", "https://node1:9200");
        stubDatanode("node2", "https://node2:9200");

        adapter.request(proxyRequest("node1"));
        adapter.request(proxyRequest("node2"));

        verify(clientProvider, times(1)).buildClient(List.of(URI.create("https://node1:9200")));
        verify(clientProvider, times(1)).buildClient(List.of(URI.create("https://node2:9200")));
    }

    @Test
    void keepsClientOpenWhenRequestFails() throws Exception {
        final OfficialOpensearchClient client = mock(OfficialOpensearchClient.class);
        when(client.sync(any(), anyString())).thenThrow(new RuntimeException("boom"));
        stubClient(client);
        stubDatanode("node1", "https://node1:9200");

        assertThatThrownBy(() -> adapter.request(proxyRequest("node1")))
                .hasMessageContaining("boom");

        verify(client, never()).close();
    }

    @Test
    void expiresAndClosesIdleClientOffTheRequestPath() throws Exception {
        final OfficialOpensearchClient first = mock(OfficialOpensearchClient.class);
        final OfficialOpensearchClient second = mock(OfficialOpensearchClient.class);
        stubSyncOk(first);
        stubSyncOk(second);
        when(clientProvider.buildClient(anyList())).thenReturn(first, second);
        stubDatanode("node1", "https://node1:9200");

        adapter.request(proxyRequest("node1"));
        ticker.advance(ProxyRequestAdapterOS.CLIENT_IDLE_TIMEOUT_MINUTES + 1, TimeUnit.MINUTES);
        final ProxyResponse response = adapter.request(proxyRequest("node1"));

        assertThat(response.status()).isEqualTo(200);
        verify(clientProvider, times(2)).buildClient(anyList());
        // The expired client is closed, but only via the removal listener, never inline.
        verify(first, times(1)).close();
        verify(second, never()).close();
    }

    @Test
    void buildsNewClientWhenDatanodeAddressChanges() throws Exception {
        stubClient(succeedingClient());
        final DataNodeDto node = mock(DataNodeDto.class);
        when(node.getTransportAddress()).thenReturn("https://node1:9200", "https://node1:9201");
        when(datanodeResolver.findByHostname("node1")).thenReturn(Optional.of(node));

        adapter.request(proxyRequest("node1"));
        adapter.request(proxyRequest("node1"));

        verify(clientProvider, times(1)).buildClient(List.of(URI.create("https://node1:9200")));
        verify(clientProvider, times(1)).buildClient(List.of(URI.create("https://node1:9201")));
    }

    @Test
    void evictsAndClosesLeastRecentlyUsedClientsWhenCacheIsFull() throws Exception {
        final OfficialOpensearchClient[] clients = new OfficialOpensearchClient[ProxyRequestAdapterOS.MAX_CACHED_CLIENTS + 1];
        for (int i = 0; i < clients.length; i++) {
            clients[i] = succeedingClient();
        }
        when(clientProvider.buildClient(anyList())).thenReturn(clients[0], java.util.Arrays.copyOfRange(clients, 1, clients.length));
        for (int i = 0; i < clients.length; i++) {
            stubDatanode("node" + i, "https://node" + i + ":9200");
        }

        for (int i = 0; i < clients.length; i++) {
            adapter.request(proxyRequest("node" + i));
        }

        // The first (now least recently used) client was evicted by the size cap and closed.
        verify(clients[0], times(1)).close();
        verify(clients[clients.length - 1], never()).close();
    }

    @Test
    void failsWithoutBuildingClientWhenDatanodeIsUnknown() {
        when(datanodeResolver.findByHostname("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adapter.request(proxyRequest("ghost")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ghost");
    }

    private OfficialOpensearchClient succeedingClient() {
        final OfficialOpensearchClient client = mock(OfficialOpensearchClient.class);
        stubSyncOk(client);
        return client;
    }

    private void stubSyncOk(OfficialOpensearchClient client) {
        when(client.sync(any(), anyString()))
                .thenAnswer(inv -> new ProxyResponse(200, InputStream.nullInputStream(), ProxyRequestAdapterOS.APPLICATION_JSON));
    }

    private OfficialOpensearchClient stubClient(OfficialOpensearchClient client) {
        when(clientProvider.buildClient(anyList())).thenReturn(client);
        return client;
    }

    private void stubDatanode(String hostname, String transportAddress) {
        final DataNodeDto node = mock(DataNodeDto.class);
        when(node.getTransportAddress()).thenReturn(transportAddress);
        when(datanodeResolver.findByHostname(hostname)).thenReturn(Optional.of(node));
    }

    private static ProxyRequest proxyRequest(String hostname) {
        return new ProxyRequest("GET", "/_cluster/health", InputStream.nullInputStream(), hostname, new MultivaluedHashMap<>());
    }

    private static final class MutableTicker extends Ticker {
        private final AtomicLong nanos = new AtomicLong();

        @Override
        public long read() {
            return nanos.get();
        }

        void advance(long amount, TimeUnit unit) {
            nanos.addAndGet(unit.toNanos(amount));
        }
    }
}
