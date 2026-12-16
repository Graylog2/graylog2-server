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
package org.graylog.datanode.opensearch.configuration.beans.impl;

import com.github.joschi.jadconfig.RepositoryException;
import com.github.joschi.jadconfig.ValidationException;
import org.assertj.core.api.Assertions;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.assertj.core.api.ListAssert;
import org.graylog.datanode.DatanodeTestUtils;
import org.graylog.datanode.OpensearchDistribution;
import org.graylog.datanode.configuration.DatanodeConfiguration;
import org.graylog.datanode.opensearch.configuration.OpensearchConfigurationParams;
import org.graylog.datanode.process.configuration.beans.DatanodeConfigurationPart;
import org.graylog2.cluster.nodes.DataNodeDto;
import org.graylog2.cluster.nodes.DataNodeStatus;
import org.graylog2.cluster.nodes.TestDataNodeNodeClusterService;
import org.graylog2.plugin.Tools;
import org.graylog2.security.jwt.IndexerJwtAuthToken;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Map;

class OpensearchClusterConfigurationBeanTest {

    final TestDataNodeNodeClusterService testNodeService = new TestDataNodeNodeClusterService();

    @BeforeEach
    void setUp() {
        testNodeService.registerServer(DataNodeDto.builder()
                .setId(Tools.generateServerId())
                .setTransportAddress("https://my_manager_node:9200")
                .setHostname("my_manager_node")
                .setDataNodeStatus(DataNodeStatus.AVAILABLE)
                .setOpensearchRoles(List.of(OpensearchNodeRole.CLUSTER_MANAGER, OpensearchNodeRole.DATA))
                .build());

        testNodeService.registerServer(DataNodeDto.builder()
                .setId(Tools.generateServerId())
                .setTransportAddress("https://my_other_manager_node:9200")
                .setHostname("my_other_manager_node")
                .setDataNodeStatus(DataNodeStatus.AVAILABLE)
                .setOpensearchRoles(List.of(OpensearchNodeRole.CLUSTER_MANAGER, OpensearchNodeRole.INGEST))
                .build());

        testNodeService.registerServer(DataNodeDto.builder()
                .setId(Tools.generateServerId())
                .setTransportAddress("https://my_warm_node:9200")
                .setHostname("my_search_node")
                .setDataNodeStatus(DataNodeStatus.AVAILABLE)
                .setOpensearchRoles(List.of("search"))
                .build());
    }

    @Test
    void testManagerNodes(@TempDir Path tempDir) throws ValidationException, RepositoryException {
        final OpensearchClusterConfigurationBean configurationBean = new OpensearchClusterConfigurationBean(DatanodeTestUtils.datanodeConfiguration(
                Map.of("hostname", "this_node_can_be_manager", "node_roles", OpensearchNodeRole.CLUSTER_MANAGER), tempDir), testNodeService);

        final DatanodeConfigurationPart configurationPart = configurationBean.buildConfigurationPart(new OpensearchConfigurationParams(DatanodeTestUtils.mockDatanodeConfiguration(tempDir), tempDir));

        // initial cluster manager nodes should only contain nodes that publish cluster_manager role, ignore all other nodes
        managerNodes(configurationPart)
                .containsOnly("my_manager_node", "my_other_manager_node", "this_node_can_be_manager");
    }

    @Test
    void testManagerNodesWithSelfNoManager(@TempDir Path tempDir) throws ValidationException, RepositoryException {
        final OpensearchClusterConfigurationBean configurationBean = new OpensearchClusterConfigurationBean(DatanodeTestUtils.datanodeConfiguration(
                Map.of("hostname", "this_node_cannot_be_manager", "node_roles", "search"), tempDir), testNodeService);

        final DatanodeConfigurationPart configurationPart = configurationBean.buildConfigurationPart(new OpensearchConfigurationParams(DatanodeTestUtils.mockDatanodeConfiguration(tempDir), tempDir));

        // initial cluster manager nodes should only contain nodes that publish cluster_manager role, ignore all other nodes
        managerNodes(configurationPart)
                .containsOnly("my_manager_node", "my_other_manager_node");
    }

    @Test
    void testManagerNodesUseNodeNames(@TempDir Path tempDir) throws ValidationException, RepositoryException {
        testNodeService.registerServer(DataNodeDto.builder()
                .setId(Tools.generateServerId())
                .setTransportAddress("https://named_manager_host:9200")
                .setHostname("named_manager_host")
                .setOpensearchNodeName("named_manager_node")
                .setDataNodeStatus(DataNodeStatus.AVAILABLE)
                .setOpensearchRoles(List.of(OpensearchNodeRole.CLUSTER_MANAGER))
                .build());

        final OpensearchClusterConfigurationBean configurationBean = new OpensearchClusterConfigurationBean(DatanodeTestUtils.datanodeConfiguration(
                Map.of("hostname", "this_node_hostname", "node_name", "this_node_name", "node_roles", OpensearchNodeRole.CLUSTER_MANAGER), tempDir), testNodeService);

        final DatanodeConfigurationPart configurationPart = configurationBean.buildConfigurationPart(new OpensearchConfigurationParams(DatanodeTestUtils.mockDatanodeConfiguration(tempDir), tempDir));

        Assertions.assertThat(configurationPart.properties().get("node.name")).isEqualTo("this_node_name");

        // entries have to match node.name; nodes without a reported node name fall back to their hostname
        managerNodes(configurationPart)
                .containsOnly("my_manager_node", "my_other_manager_node", "named_manager_node", "this_node_name");
    }

    @Test
    void testPublishHostDefaultsToHostname(@TempDir Path tempDir) throws ValidationException, RepositoryException {
        final OpensearchClusterConfigurationBean configurationBean = new OpensearchClusterConfigurationBean(DatanodeTestUtils.datanodeConfiguration(
                Map.of("hostname", "this_node_hostname"), tempDir), testNodeService);

        final DatanodeConfigurationPart configurationPart = configurationBean.buildConfigurationPart(new OpensearchConfigurationParams(DatanodeTestUtils.mockDatanodeConfiguration(tempDir), tempDir));

        Assertions.assertThat(configurationPart.properties().get("network.publish_host")).isEqualTo("this_node_hostname");
    }

    @Test
    void testPublishHostOverride(@TempDir Path tempDir) throws ValidationException, RepositoryException {
        final OpensearchClusterConfigurationBean configurationBean = new OpensearchClusterConfigurationBean(DatanodeTestUtils.datanodeConfiguration(
                Map.of("hostname", "this_node_hostname", "opensearch_network_publish_host", "externally-routable.example.org"), tempDir), testNodeService);

        final DatanodeConfigurationPart configurationPart = configurationBean.buildConfigurationPart(new OpensearchConfigurationParams(DatanodeTestUtils.mockDatanodeConfiguration(tempDir), tempDir));

        Assertions.assertThat(configurationPart.properties().get("network.publish_host")).isEqualTo("externally-routable.example.org");
    }

    @Test
    void testManagerNodesWithNoRolesSet(@TempDir Path tempDir) throws ValidationException, RepositoryException {
        final OpensearchClusterConfigurationBean configurationBean = new OpensearchClusterConfigurationBean(DatanodeTestUtils.datanodeConfiguration(
                Map.of("hostname", "this_node_can_be_manager"), tempDir), testNodeService);

        final DatanodeConfigurationPart configurationPart = configurationBean.buildConfigurationPart(new OpensearchConfigurationParams(DatanodeTestUtils.mockDatanodeConfiguration(tempDir), tempDir));

        // initial cluster manager nodes should only contain nodes that publish cluster_manager role, ignore all other nodes
        managerNodes(configurationPart)
                .containsOnly("my_manager_node", "my_other_manager_node", "this_node_can_be_manager");
    }

    @Test
    void testConfiguredManagerNodes(@TempDir Path tempDir) throws ValidationException, RepositoryException {
        final OpensearchClusterConfigurationBean configurationBean = new OpensearchClusterConfigurationBean(DatanodeTestUtils.datanodeConfiguration(
                Map.of("hostname", "this_node_hostname", "initial_cluster_manager_nodes", "first_node, second_node,,third_node"), tempDir), testNodeService);

        final DatanodeConfigurationPart configurationPart = configurationBean.buildConfigurationPart(new OpensearchConfigurationParams(DatanodeTestUtils.mockDatanodeConfiguration(tempDir), tempDir));

        managerNodes(configurationPart)
                .containsExactly("first_node", "second_node", "third_node");
    }

    @Test
    void testDiscoverySeedHosts(@TempDir Path tempDir) throws ValidationException, RepositoryException {
        final OpensearchClusterConfigurationBean configurationBean = new OpensearchClusterConfigurationBean(DatanodeTestUtils.datanodeConfiguration(
                Map.of("hostname", "this_node_hostname", "opensearch_discovery_seed_hosts", "first_host:9300,second_host:9300"), tempDir), testNodeService);

        final DatanodeConfigurationPart configurationPart = configurationBean.buildConfigurationPart(new OpensearchConfigurationParams(DatanodeTestUtils.mockDatanodeConfiguration(tempDir), tempDir));

        Assertions.assertThat(configurationPart.properties())
                .extractingByKey("discovery.seed_hosts")
                .asInstanceOf(InstanceOfAssertFactories.list(String.class))
                .containsExactly("first_host:9300", "second_host:9300");
    }

    private static ListAssert<String> managerNodes(DatanodeConfigurationPart configurationPart) {
        return Assertions.assertThat(configurationPart.properties())
                .extractingByKey("cluster.initial_cluster_manager_nodes")
                .asInstanceOf(InstanceOfAssertFactories.list(String.class));
    }
}
