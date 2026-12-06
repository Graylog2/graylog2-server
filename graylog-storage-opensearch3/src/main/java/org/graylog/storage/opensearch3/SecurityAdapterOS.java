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

import jakarta.inject.Inject;
import org.graylog2.indexer.security.SecurityAdapter;
import org.opensearch.client.json.JsonData;
import org.opensearch.client.opensearch.security.CreateRoleMappingResponse;
import org.opensearch.client.opensearch.security.GetRoleMappingsResponse;
import org.opensearch.client.opensearch.security.PatchRoleMappingResponse;
import org.opensearch.client.opensearch.security.RoleMapping;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * see: https://opensearch.org/docs/latest/security/access-control/api/
 */
public class SecurityAdapterOS implements SecurityAdapter {

    /**
     * Serializes the read-modify-write of role mappings within this node. The adapter is not bound as a singleton,
     * so the lock is static. Concurrent changes from other Graylog nodes or other clients can still be lost.
     */
    private static final Object ROLE_MAPPING_LOCK = new Object();

    private final OfficialOpensearchClient client;

    @Inject
    public SecurityAdapterOS(OfficialOpensearchClient openSearchClient) {
        this.client = openSearchClient;
    }

    @Override
    public Mapping getMappingForRole(final String role) {
        final RoleMapping roleMapping = findRoleMapping(role)
                .orElseThrow(() -> new IllegalArgumentException(f("No role mapping exists for role %s", role)));
        return new Mapping(roleMapping.backendRoles(), roleMapping.hosts(), roleMapping.users());
    }

    @Override
    public MappingResponse addUserToRoleMapping(final String role, final String user) {
        synchronized (ROLE_MAPPING_LOCK) {
            return addUser(role, user);
        }
    }

    @Override
    public MappingResponse removeUserFromRoleMapping(final String role, final String user) {
        synchronized (ROLE_MAPPING_LOCK) {
            return removeUser(role, user);
        }
    }

    private MappingResponse addUser(final String role, final String user) {
        final Optional<RoleMapping> roleMapping = findRoleMapping(role);
        if (roleMapping.isEmpty()) {
            return createRoleMapping(role, user);
        }
        final List<String> users = roleMapping.get().users();
        if (users.contains(user)) {
            return MappingResponse.OK_USER_ALREADY_IN_MAPPING;
        }
        final List<String> newUsers = new ArrayList<>(users);
        newUsers.add(user);
        return replaceRoleUsers(role, user, newUsers);
    }

    private MappingResponse removeUser(final String role, final String user) {
        final List<String> users = findRoleMapping(role).map(RoleMapping::users).orElse(List.of());
        if (!users.contains(user)) {
            return MappingResponse.OK_USER_NOT_IN_MAPPING;
        }
        return replaceRoleUsers(role, user, users.stream().filter(u -> !u.equals(user)).toList());
    }

    /**
     * Reads the role mapping via the list endpoint, because the single-mapping endpoint answers a missing mapping
     * with a 404 body that the client cannot parse.
     */
    private Optional<RoleMapping> findRoleMapping(final String role) {
        final GetRoleMappingsResponse response = client.sync(c -> c.security().getRoleMappings(), f("Unable to retrieve role mapping for role %s", role));
        return Optional.ofNullable(response.get(role));
    }

    /**
     * Replaces the users of an existing role mapping and leaves its other fields untouched.
     * <p>
     * JSON patch "add" on an existing key replaces its value, so the complete new list has to be sent.
     * Neither appending ("/users/-") nor "remove" with a value can be used: appending fails if the mapping has no
     * "users" key, and "remove" deletes the whole key, ignoring the value.
     */
    private MappingResponse replaceRoleUsers(final String role, final String changedUser, final List<String> users) {
        final PatchRoleMappingResponse response = client.sync(c -> c.security().patchRoleMapping(r -> r.role(role)
                        .operations(op -> op.op("add").path("/users").value(JsonData.of(users)))),
                f("Could not update user %s in role mapping %s", changedUser, role));
        return new MappingResponse(response.status(), response.message());
    }

    private MappingResponse createRoleMapping(final String role, final String user) {
        final CreateRoleMappingResponse response = client.sync(c -> c.security().createRoleMapping(r -> r.role(role).users(user)),
                f("Could not create role mapping %s for user %s", role, user));
        return new MappingResponse(response.status(), response.message());
    }
}
