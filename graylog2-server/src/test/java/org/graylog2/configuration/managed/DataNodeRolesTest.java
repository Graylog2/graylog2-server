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
package org.graylog2.configuration.managed;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DataNodeRolesTest {
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "cluster_manager,data,ingest | | true",
            "ingest | cluster_manager,data | true",
            "data | cluster_manager;ingest | true",
            "master, data | | true",
            " Cluster_Manager , DATA | | true",
            "data,ingest | | false",
            "cluster_manager,ingest | | false",
            "ingest | ingest;remote_cluster_client | false",
            "cluster_manager | data,ingest;cluster_manager | true",
    })
    void refusesRolesNoNodeKeeps(String roles, String otherNodesRoles, boolean valid) {
        final List<String> others = otherNodesRoles == null ? List.of() : Arrays.asList(otherNodesRoles.split(";"));

        assertThat(DataNodeRoles.check(roles, others).isEmpty())
                .describedAs("%s with other nodes %s", roles, others)
                .isEqualTo(valid);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "search | true",
            " Search | true",
            "cluster_manager,data,warm | true",
            "cluster_manager,data,search | false",
            "search, ingest | false",
    })
    void refusesTheSearchRoleCombinedWithOthers(String roles, boolean valid) {
        assertThat(DataNodeRoles.checkSearchRole(roles).isEmpty())
                .describedAs(roles)
                .isEqualTo(valid);
    }

    @Test
    void namesTheRoleNoNodeKeeps() {
        assertThat(DataNodeRoles.check("data", List.of("ingest"))).contains(
                "No other Data Node has the Cluster manager role, which the cluster can't work without. "
                        + "Keep it on this Data Node, or add it to another Data Node first.");
    }

    @Test
    void namesEveryRoleNoNodeKeeps() {
        assertThat(DataNodeRoles.check("ingest", List.of())).contains(
                "No other Data Node has the Cluster manager and Data roles, which the cluster can't work without. "
                        + "Keep them on this Data Node, or add them to another Data Node first.");
    }
}
