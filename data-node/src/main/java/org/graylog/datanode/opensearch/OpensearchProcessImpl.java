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
package org.graylog.datanode.opensearch;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.joschi.jadconfig.util.Duration;
import com.github.joschi.jadconfig.util.Size;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.eventbus.EventBus;
import com.google.common.eventbus.Subscribe;
import com.google.common.net.HostAndPort;
import com.google.common.util.concurrent.ThreadFactoryBuilder;
import jakarta.inject.Inject;
import org.apache.commons.collections4.queue.CircularFifoQueue;
import org.apache.commons.exec.ExecuteException;
import org.apache.commons.io.FileUtils;
import org.graylog.datanode.Configuration;
import org.graylog.datanode.configuration.DatanodeConfiguration;
import org.graylog.datanode.configuration.DatanodeKeystore;
import org.graylog.datanode.configuration.variants.OpensearchCertificates;
import org.graylog.datanode.opensearch.cli.OpensearchCommandLineProcess;
import org.graylog.datanode.opensearch.configuration.OpensearchConfiguration;
import org.graylog.datanode.opensearch.statemachine.OpensearchEvent;
import org.graylog.datanode.opensearch.statemachine.OpensearchState;
import org.graylog.datanode.opensearch.statemachine.OpensearchStateMachine;
import org.graylog.datanode.periodicals.ClusterStateResponse;
import org.graylog.datanode.process.ProcessInformation;
import org.graylog.datanode.process.ProcessListener;
import org.graylog.storage.opensearch3.ClusterAdapterOS;
import org.graylog.storage.opensearch3.OfficialOpensearchClient;
import org.graylog.storage.opensearch3.OfficialOpensearchClientProvider;
import org.graylog.storage.opensearch3.OfficialOpensearchClientProvider.TransportConfig;
import org.graylog.storage.opensearch3.client.CustomAsyncOpenSearchClient;
import org.graylog.storage.opensearch3.client.CustomOpenSearchClient;
import org.graylog2.configuration.ElasticsearchClientConfiguration;
import org.graylog2.datanode.DataNodeLifecycleEvent;
import org.graylog2.datanode.DataNodeLifecycleTrigger;
import org.graylog2.datanode.DataNodeNotficationEvent;
import org.graylog2.events.ClusterEventBus;
import org.graylog2.notifications.Notification;
import org.graylog2.plugin.system.NodeId;
import org.graylog2.security.CustomCAX509TrustManager;
import org.graylog2.security.TrustManagerAggregator;
import org.graylog2.security.TrustManagerAndSocketFactoryProvider;
import org.opensearch.client.opensearch.generic.Request;
import org.opensearch.client.opensearch.generic.Requests;
import org.opensearch.client.transport.OpenSearchTransport;
import org.opensearch.client.transport.httpclient5.ResponseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import oshi.SystemInfo;
import oshi.hardware.GlobalMemory;

import javax.annotation.Nonnull;
import javax.net.ssl.SSLContext;
import javax.net.ssl.X509TrustManager;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.graylog2.shared.utilities.StringUtils.f;

public class OpensearchProcessImpl implements OpensearchProcess, ProcessListener {

    private static final Logger LOG = LoggerFactory.getLogger(OpensearchProcessImpl.class);
    private static final long MEMORY_RATIO_THRESHOLD = 2;
    private static final int CLUSTER_REQUEST_TIMEOUT = 30;
    private static final long CGROUP_V1_UNLIMITED_THRESHOLD = 1L << 60;

    @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
    private Optional<OpensearchConfiguration> opensearchConfiguration = Optional.empty();
    @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
    private Optional<OfficialOpensearchClient> openSearchClient = Optional.empty();
    @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
    private Optional<Supplier<OfficialOpensearchClient>> adminClientFactory = Optional.empty();
    private ClusterAdapterOS clusterAdapter;

    private final OpensearchStateMachine processState;

    private final DatanodeConfiguration datanodeConfiguration;

    private OpensearchCommandLineProcess commandLineProcess;

    private final Queue<String> stdout;
    private final Queue<String> stderr;
    private final CustomCAX509TrustManager trustManager;
    private final Configuration configuration;
    private final ObjectMapper objectMapper;
    private final String nodeName;
    private final NodeId nodeId;
    private final EventBus eventBus;
    private final ClusterEventBus clusterEventBus;
    private final DatanodeKeystore datanodeKeystore;
    private final CertificateReloadVerifier certificateReloadVerifier;


    static final String CLUSTER_ROUTING_ALLOCATION_EXCLUDE_SETTING = "cluster.routing.allocation.exclude._name";
    boolean allocationExcludeChecked = false;

    @Inject
    OpensearchProcessImpl(DatanodeConfiguration datanodeConfiguration, final CustomCAX509TrustManager trustManager,
                          final Configuration configuration,
                          ObjectMapper objectMapper, OpensearchStateMachine processState, NodeId nodeId, EventBus eventBus,
                          ClusterEventBus clusterEventBus, DatanodeKeystore datanodeKeystore,
                          CertificateReloadVerifier certificateReloadVerifier) {
        this.datanodeConfiguration = datanodeConfiguration;
        this.processState = processState;
        this.stdout = new CircularFifoQueue<>(datanodeConfiguration.processLogsBufferSize());
        this.stderr = new CircularFifoQueue<>(datanodeConfiguration.processLogsBufferSize());
        this.trustManager = trustManager;
        this.configuration = configuration;
        this.objectMapper = objectMapper;
        this.nodeName = configuration.getDatanodeNodeName();
        this.nodeId = nodeId;
        this.eventBus = eventBus;
        this.clusterEventBus = clusterEventBus;
        this.datanodeKeystore = datanodeKeystore;
        this.certificateReloadVerifier = certificateReloadVerifier;
        eventBus.register(this);
    }

    /**
     * We have to combine the system-wide trust manager with a manager that trusts certificates used to secure
     * the datanode's opensearch process.
     *
     * @param truststore truststore containing certificates used to secure datanode's opensearch
     * @return combined trust manager
     */
    @Nonnull
    private X509TrustManager createAggregatedTrustManager(KeyStore truststore) {
        return new TrustManagerAggregator(List.of(this.trustManager, TrustManagerAggregator.trustManagerFromKeystore(truststore)));
    }

    @Override
    public List<String> stdOutLogs() {
        return stdout.stream().toList();
    }

    @Override
    public List<String> stdErrLogs() {
        return stderr.stream().toList();
    }

    public Optional<OfficialOpensearchClient> openSearchClient() {
        return openSearchClient;
    }

    @Override
    public Optional<OfficialOpensearchClient> createAdminClient() {
        return adminClientFactory.map(Supplier::get);
    }

    public OpensearchInfo processInfo() {
        return new OpensearchInfo(configuration.getDatanodeNodeName(), processState.getState(), getOpensearchBaseUrl().map(URI::toString).orElse(null), commandLineProcess != null ? commandLineProcess.processInfo() : ProcessInformation.empty());
    }

    @Override
    public Optional<URI> getOpensearchBaseUrl() {
        return opensearchConfiguration.map(OpensearchConfiguration::getRestBaseUrl);
    }

    @Override
    public String getOpensearchClusterUrl() {
        // HostAndPort brackets IPv6 literals ("[2001:db8::1]:9300"); a plain concatenation would produce
        // "2001:db8::1:9300", which is itself a valid IPv6 address and would silently point peers to the wrong host.
        return HostAndPort.fromParts(configuration.getOpensearchNetworkPublishHost(), configuration.getOpensearchTransportPort()).toString();
    }

    @Override
    public String getDatanodeRestApiUrl() {
        final boolean secured = opensearchConfiguration.map(OpensearchConfiguration::isHttpsEnabled).orElse(false);
        String protocol = secured ? "https" : "http";
        String host = configuration.getHostname();
        final int port = configuration.getDatanodeHttpPort();
        return String.format(Locale.ROOT, "%s://%s:%d", protocol, host, port);
    }

    @Override
    public List<String> getOpensearchRoles() {
        return opensearchConfiguration.map(OpensearchConfiguration::opensearchRoles).orElse(List.of());
    }

    public void onEvent(OpensearchEvent event) {
        LOG.debug("Process event: " + event);
        this.processState.fire(event);
    }

    public boolean isInState(OpensearchState expectedState) {
        return this.processState.getState().equals(expectedState);
    }

    @Deprecated
    @Override
    public void configure(OpensearchConfiguration configuration) {
        this.opensearchConfiguration = Optional.of(configuration);
        // refresh TM if the SSL certs changed
        trustManager.refresh();
    }

    @Override
    public void removeConfiguration() {
        LOG.info("Opensearch process is stopping now and removing configuration later");
        stop();
        LOG.info("Opensearch process has been stopped, removing configuration optional");
        this.opensearchConfiguration = Optional.empty();
    }

    @VisibleForTesting
    void checkConfiguredHeap() {
        if (!configuration.isOpensearchHeapSizeWarningEnabled()) {
            return;
        }
        Size heap = Size.parse(configuration.getOpensearchHeap());
        long heapBytes = heap.toBytes();
        final MemoryValues memoryValues = getContainerMemory().orElseGet(() -> {
            final GlobalMemory memory = getGlobalMemory();
            return new MemoryValues(memory.getTotal(), memory.getAvailable());
        });
        long buffer = 2 * 1024 * 1024 * 1024L;
        long freeMemory = memoryValues.available() - buffer;
        float memoryRatio = (float) freeMemory / heapBytes;
        if (memoryRatio > MEMORY_RATIO_THRESHOLD) {
            LOG.warn("There appears to be about {} times more available memory than the heap size configured for this data node.", memoryRatio);
            final String recommendedMemory = FileUtils.byteCountToDisplaySize(memoryValues.total() / 2);
            clusterEventBus.post(new DataNodeNotficationEvent(nodeId.getNodeId(), Notification.Type.DATA_NODE_HEAP_WARNING,
                    Notification.Severity.NORMAL,
                    Map.of("hostname", configuration.getHostname(),
                            "memoryRatio", f("%.1f", memoryRatio),
                            "totalMemory", FileUtils.byteCountToDisplaySize(memoryValues.total()),
                            "availableMemory", FileUtils.byteCountToDisplaySize(memoryValues.available()),
                            "recommendedMemory", recommendedMemory,
                            "recommendedMemorySetting", recommendedMemorySetting(recommendedMemory),
                            "heapSize", FileUtils.byteCountToDisplaySize(heapBytes))));
        }
    }

    @VisibleForTesting
    Optional<MemoryValues> getContainerMemory() {
        return readCgroupV2Memory().or(this::readCgroupV1Memory);
    }

    private Optional<MemoryValues> readCgroupV2Memory() {
        final Optional<String> rawLimit = readFirstLine(cgroupV2MemoryMaxPath());
        final Optional<String> rawUsed = readFirstLine(cgroupV2MemoryCurrentPath());
        if (rawLimit.isEmpty() || rawUsed.isEmpty()) {
            return Optional.empty();
        }

        if ("max".equalsIgnoreCase(rawLimit.get().trim())) {
            return Optional.empty();
        }

        final Optional<Long> limit = parseLong(rawLimit.get());
        final Optional<Long> used = parseLong(rawUsed.get());
        if (limit.isEmpty() || used.isEmpty()) {
            return Optional.empty();
        }

        return memoryValues(limit.get(), used.get());
    }

    private Optional<MemoryValues> readCgroupV1Memory() {
        final Optional<Long> limit = readFirstLine(cgroupV1MemoryLimitPath()).flatMap(this::parseLong);
        final Optional<Long> used = readFirstLine(cgroupV1MemoryUsagePath()).flatMap(this::parseLong);
        if (limit.isEmpty() || used.isEmpty()) {
            return Optional.empty();
        }

        if (limit.get() >= CGROUP_V1_UNLIMITED_THRESHOLD) {
            return Optional.empty();
        }

        return memoryValues(limit.get(), used.get());
    }

    private Optional<MemoryValues> memoryValues(long total, long used) {
        if (total <= 0 || used < 0) {
            return Optional.empty();
        }
        return Optional.of(new MemoryValues(total, Math.max(0, total - used)));
    }

    private Optional<Long> parseLong(String value) {
        try {
            return Optional.of(Long.parseLong(value.trim()));
        } catch (NumberFormatException ignored) {
            return Optional.empty();
        }
    }

    @VisibleForTesting
    Optional<String> readFirstLine(Path path) {
        try (Stream<String> lines = Files.lines(path)) {
            return lines.findFirst();
        } catch (IOException ignored) {
            return Optional.empty();
        }
    }

    @VisibleForTesting
    Path cgroupV2MemoryMaxPath() {
        return Path.of("/sys/fs/cgroup/memory.max");
    }

    @VisibleForTesting
    Path cgroupV2MemoryCurrentPath() {
        return Path.of("/sys/fs/cgroup/memory.current");
    }

    @VisibleForTesting
    Path cgroupV1MemoryLimitPath() {
        return Path.of("/sys/fs/cgroup/memory/memory.limit_in_bytes");
    }

    @VisibleForTesting
    Path cgroupV1MemoryUsagePath() {
        return Path.of("/sys/fs/cgroup/memory/memory.usage_in_bytes");
    }

    protected static String recommendedMemorySetting(String recommendedMemory) {
        // opensearch values need to be in different format, same as java heap config values. Example: 7GB => 7g, 512MB => 512m
        return recommendedMemory.replace("B", "").replace(" ", "").toLowerCase(Locale.ROOT);
    }

    protected GlobalMemory getGlobalMemory() {
        SystemInfo systemInfo = new SystemInfo();
        GlobalMemory memory = systemInfo.getHardware().getMemory();
        return memory;
    }

    @VisibleForTesting
    record MemoryValues(long total, long available) {}

    @Subscribe
    public void onNotificationEvent(DataNodeNotficationEvent event) {
        // we need a subscriber in the data node, otherwise this event will be ignored due to it having no subscribers
    }

    @Override
    public synchronized void start() {
        opensearchConfiguration.ifPresentOrElse(
                (config -> {
                    boolean startedPreviously = Objects.nonNull(commandLineProcess) && commandLineProcess.processInfo().alive();
                    if (startedPreviously) {
                        stop();
                    }

                    commandLineProcess = new OpensearchCommandLineProcess(config, this);
                    commandLineProcess.start();

                    createOpenSearchClient(config);
                    checkConfiguredHeap();

                    }),
                    () -> {throw new IllegalArgumentException("Opensearch configuration required but not supplied!");}
            );
    }

    private void createOpenSearchClient(OpensearchConfiguration config) {
        URI host = config.getRestBaseUrl();
        ElasticsearchClientConfiguration clientConfiguration = new ElasticsearchClientConfiguration();
        final X509TrustManager aggregatedTrustManager = createAggregatedTrustManager(config.trustStore());
        TrustManagerAndSocketFactoryProvider tmProvider;
        try {
            tmProvider = new TrustManagerAndSocketFactoryProvider(aggregatedTrustManager);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        OfficialOpensearchClientProvider provider = new OfficialOpensearchClientProvider(
                List.of(host),
                datanodeConfiguration.indexerJwtAuthToken(),
                null,
                clientConfiguration,
                objectMapper,
                tmProvider

        );
        this.openSearchClient = Optional.of(provider.get());
        this.clusterAdapter = new ClusterAdapterOS(openSearchClient.get(), Duration.seconds(CLUSTER_REQUEST_TIMEOUT));
        // created on demand, so the client always uses the current certificate, even after a renewal
        this.adminClientFactory = config.certificates().map(certificates -> () -> buildAdminClient(provider, host, certificates, aggregatedTrustManager));
    }

    private OfficialOpensearchClient buildAdminClient(OfficialOpensearchClientProvider provider, URI host, OpensearchCertificates certificates, X509TrustManager trustManager) {
        try {
            final SSLContext sslContext = certificates.createTransportClientSslContext(trustManager);
            final OpenSearchTransport transport = provider.buildTransport(List.of(host), TransportConfig.clientCertAuth(sslContext));
            return new OfficialOpensearchClient(new CustomOpenSearchClient(transport), new CustomAsyncOpenSearchClient(transport), objectMapper);
        } catch (GeneralSecurityException e) {
            throw new RuntimeException("Failed to create opensearch admin client", e);
        }
    }

    /**
     * reset allocation exclude status on restart to allow removed nodes to rejoin the cluster
     */
    private void checkAllocationEnabledStatus() {
        if (openSearchClient().isPresent()) {
            final String setting = clusterAdapter().getClusterSetting(CLUSTER_ROUTING_ALLOCATION_EXCLUDE_SETTING);
            if (nodeName.equalsIgnoreCase(setting)) {
                clusterAdapter().updateClusterSetting(CLUSTER_ROUTING_ALLOCATION_EXCLUDE_SETTING, "", false);
            }
            allocationExcludeChecked = true;
        }
    }


    @Override
    public synchronized void stop() {
        stopProcess();
        stopClient();
    }

    private void stopClient() {
        openSearchClient().ifPresent(OfficialOpensearchClient::close);
    }

    private void stopProcess() {
        if (this.commandLineProcess != null) {
            commandLineProcess.close();
            this.commandLineProcess = null;
        }
    }

    @VisibleForTesting
    public ClusterAdapterOS clusterAdapter() {
        return clusterAdapter;
    }

    @Override
    public void remove() {
        LOG.info("Starting removal of OpenSearch node");
        openSearchClient().ifPresent(client -> {
            boolean ack = clusterAdapter()
                    .updateClusterSetting(CLUSTER_ROUTING_ALLOCATION_EXCLUDE_SETTING, nodeName, false);

            if (ack) {
                allocationExcludeChecked = false; // reset to rejoin cluster in case of failure
                @SuppressWarnings("resource")
                final ScheduledExecutorService executorService = Executors.newSingleThreadScheduledExecutor(
                        new ThreadFactoryBuilder().setNameFormat("datanode-removal").build());
                executorService.scheduleAtFixedRate(() -> checkRemovalStatus(executorService), 10, 10, TimeUnit.SECONDS);
            } else {
                throw new RuntimeException("Failed to exclude node from cluster allocation");
            }

        });
    }

    /**
     * started by onRemove() to check if all shards have been relocated
     */
    void checkRemovalStatus(ScheduledExecutorService executorService) {
        if (openSearchClient().isPresent()) {
            clusterAdapter().clusterHealthStats().ifPresent(health -> {
                if (health.shards().relocating() == 0) {
                    onEvent(OpensearchEvent.PROCESS_STOPPED);
                    executorService.shutdown();
                    eventBus.post(DataNodeLifecycleEvent.create(nodeId.getNodeId(), DataNodeLifecycleTrigger.REMOVED));
                }
            });
        }
    }

    @Override
    public void reloadCertificates() {
        // only verify the reload if we're actually about to trigger one - queuing a verification regardless of
        // whether commandLineProcess is running would leave it waiting for a certificate that opensearch was never
        // even asked to pick up, and it would incorrectly escalate once its grace period runs out.
        if (commandLineProcess != null) {
            commandLineProcess.hotReload();
            // CertificateReloadVerifier is a singleton: queuing this verification automatically supersedes
            // whatever verification was still in flight for a previous reload.
            certificateReloadVerifier.verify(datanodeKeystore.getCertificateSerialNumber(), this::getOpensearchBaseUrl);
        }
    }

    @Override
    public void onStart() {
    }

    @Override
    public void onStdOut(String line) {
        LOG.info(line);
        stdout.offer(line);
    }

    @Override
    public void onStdErr(String line) {
        LOG.warn(line);
        stderr.offer(line);
    }

    @Override
    public void onProcessComplete(int exitValue) {
        LOG.info("Opensearch process completed with exit code {}", exitValue);
        onEvent(OpensearchEvent.PROCESS_TERMINATED);
    }

    @Override
    public void onProcessFailed(ExecuteException e) {
        LOG.warn("Opensearch process failed", e);
        onEvent(OpensearchEvent.PROCESS_TERMINATED);
    }


    @Override
    public void available() {
        if (!allocationExcludeChecked) {
            this.checkAllocationEnabledStatus();
        }
    }

    @Override
    public boolean isManagerNode() {
        return openSearchClient()
                .flatMap(this::requestClusterState)
                .map(r -> r.nodes().get(r.clusterManagerNode()))
                .map(managerNode -> configuration.getDatanodeNodeName().equals(managerNode.name()))
                .orElse(false);
    }

    @Override
    public List<String> configurationWarnings() {
        return opensearchConfiguration.map(OpensearchConfiguration::warnings).orElse(List.of());
    }

    private Optional<ClusterStateResponse> requestClusterState(OfficialOpensearchClient client) {
        Request request = Requests.builder()
                .method("GET")
                .endpoint("/_cluster/state")
                .build();
        try {
            JsonNode jsonNode = client.performRequest(request, "Failed to obtain cluster state response");
            ClusterStateResponse state = objectMapper.convertValue(jsonNode, ClusterStateResponse.class);
            return Optional.of(state);
        } catch (RuntimeException e) {
            if (isClusterStateTemporarilyUnavailable(e)) {
                LOG.debug("Cluster state temporarily unavailable, cannot determine cluster manager node yet", e);
                return Optional.empty();
            }
            throw e;
        }
    }

    /**
     * Right after a (re)start, OpenSearch can respond to /_cluster/state with a transient 503 for
     * reasons unrelated to this node's own health — e.g. "security_exception" while the Security
     * plugin is still loading its config, or "cluster_manager_not_discovered_exception" while the
     * cluster is still (re-)electing a manager node. A 503 here just means "not answerable yet", not
     * that this process is unhealthy, so it shouldn't be treated as a heartbeat/health-check failure.
     */
    private boolean isClusterStateTemporarilyUnavailable(Throwable t) {
        for (Throwable cause = t; cause != null; cause = cause.getCause()) {
            if (cause instanceof ResponseException responseException && responseException.status() == 503) {
                return true;
            }
        }
        return false;
    }

}
