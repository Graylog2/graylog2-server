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

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Checks that the roles of a Data Node don't leave the cluster without a cluster manager or without a node for data.
 * Removing either role is fine for dedicated nodes, but OpenSearch can't form a cluster or store indices once no node
 * has it any more, and the Data Nodes then fail to start.
 */
public final class DataNodeRoles {
    public static final String NAME = "node_roles";

    private record RequiredRole(Set<String> names, String label) {}

    // "master" is the deprecated name of the cluster manager role, which configuration files can still contain
    private static final List<RequiredRole> REQUIRED_ROLES = List.of(
            new RequiredRole(Set.of("cluster_manager", "master"), "Cluster manager"),
            new RequiredRole(Set.of("data"), "Data"));

    private DataNodeRoles() {
    }

    /**
     * @param roles           the roles the changed node would have
     * @param otherNodesRoles the roles of the other Data Nodes
     * @return why the roles are refused, empty if every required role is kept by some node
     */
    public static Optional<String> check(String roles, Collection<String> otherNodesRoles) {
        final List<String> missing = REQUIRED_ROLES.stream()
                .filter(required -> !hasRole(roles, required)
                        && otherNodesRoles.stream().noneMatch(other -> hasRole(other, required)))
                .map(RequiredRole::label)
                .toList();
        if (missing.isEmpty()) {
            return Optional.empty();
        }
        final boolean several = missing.size() > 1;
        return Optional.of(f("No other Data Node has the %s %s, which the cluster can't work without. Keep %s on "
                        + "this Data Node, or add %s to another Data Node first.",
                String.join(" and ", missing), several ? "roles" : "role", several ? "them" : "it",
                several ? "them" : "it"));
    }

    private static boolean hasRole(String roles, RequiredRole required) {
        return Arrays.stream(roles.split(","))
                .map(role -> role.trim().toLowerCase(Locale.ROOT))
                .anyMatch(required.names()::contains);
    }
}
