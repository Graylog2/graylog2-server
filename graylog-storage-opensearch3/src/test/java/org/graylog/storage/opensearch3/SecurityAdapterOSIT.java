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

import org.assertj.core.api.Assertions;
import org.graylog.storage.opensearch3.testing.OpenSearchInstance;
import org.graylog.testing.elasticsearch.SearchInstance;
import org.graylog2.indexer.security.SecurityAdapter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SecurityAdapterOSIT {

    public static final String TESTED_ROLE = "all_access";
    public static final String USERNAME = "max.mustermann";
    public static final String OTHER_USERNAME = "erika.musterfrau";
    // A role that ships with OpenSearch but has no role mapping
    public static final String UNMAPPED_ROLE = "alerting_read_access";
    @SearchInstance
    public final OpenSearchInstance openSearchInstance = OpenSearchInstance.createSecured();

    private SecurityAdapterOS adapter;

    @BeforeEach
    void setUp() {
        adapter = new SecurityAdapterOS(openSearchInstance.getOfficialOpensearchClient());
    }

    /**
     * The secured instance is not cached, so every test starts its own container. Stop it right away instead of
     * keeping all of them running until the JVM shuts down.
     */
    @AfterEach
    void tearDown() {
        openSearchInstance.close();
    }

    @Test
    void testMappings() {
        // initially there are no users for this role mapping
        Assertions.assertThat(adapter.getMappingForRole(TESTED_ROLE).users()).isEmpty();

        // add one user and verify that updated
        assertUsersModified(adapter.addUserToRoleMapping(TESTED_ROLE, USERNAME), "'all_access' updated.");

        // repeatedly add the same user, verify that no duplicates are there
        assertUsersModified(adapter.addUserToRoleMapping(TESTED_ROLE, USERNAME), "User already in mapping");

        Assertions.assertThat(adapter.getMappingForRole(TESTED_ROLE).users())
                .hasSize(1)
                .containsExactly(USERNAME);

        // remove the user for the first time
        assertUsersModified(adapter.removeUserFromRoleMapping(TESTED_ROLE, USERNAME), "'all_access' updated.");

        // and once again to check that this doesn't lead to any error
        assertUsersModified(adapter.removeUserFromRoleMapping(TESTED_ROLE, USERNAME), "User not in mapping");

        // the mapping should be empty at the end of the test
        Assertions.assertThat(adapter.getMappingForRole(TESTED_ROLE).users()).isEmpty();
    }

    @Test
    void addingUserKeepsOtherUsers() {
        adapter.addUserToRoleMapping(TESTED_ROLE, USERNAME);
        assertUsersModified(adapter.addUserToRoleMapping(TESTED_ROLE, OTHER_USERNAME), "'all_access' updated.");

        Assertions.assertThat(adapter.getMappingForRole(TESTED_ROLE).users())
                .containsExactlyInAnyOrder(USERNAME, OTHER_USERNAME);
    }

    @Test
    void removingUserKeepsOtherUsers() {
        adapter.addUserToRoleMapping(TESTED_ROLE, USERNAME);
        adapter.addUserToRoleMapping(TESTED_ROLE, OTHER_USERNAME);

        assertUsersModified(adapter.removeUserFromRoleMapping(TESTED_ROLE, USERNAME), "'all_access' updated.");
        Assertions.assertThat(adapter.getMappingForRole(TESTED_ROLE).users()).containsExactly(OTHER_USERNAME);

        // removing a user that is not in the mapping must not touch the others
        assertUsersModified(adapter.removeUserFromRoleMapping(TESTED_ROLE, "nobody"), "User not in mapping");
        Assertions.assertThat(adapter.getMappingForRole(TESTED_ROLE).users()).containsExactly(OTHER_USERNAME);
    }

    @Test
    void changingUsersKeepsBackendRolesAndHosts() {
        final SecurityAdapter.Mapping initialMapping = adapter.getMappingForRole(TESTED_ROLE);
        Assertions.assertThat(initialMapping.backendRoles()).isNotEmpty();
        openSearchInstance.getOfficialOpensearchClient().sync(c -> c.security().createRoleMapping(r -> r.role(TESTED_ROLE)
                .backendRoles(initialMapping.backendRoles())
                .hosts("example.org")), "Could not set role mapping");

        adapter.addUserToRoleMapping(TESTED_ROLE, USERNAME);
        adapter.addUserToRoleMapping(TESTED_ROLE, OTHER_USERNAME);
        adapter.removeUserFromRoleMapping(TESTED_ROLE, USERNAME);

        final SecurityAdapter.Mapping mapping = adapter.getMappingForRole(TESTED_ROLE);
        Assertions.assertThat(mapping.backendRoles()).isEqualTo(initialMapping.backendRoles());
        Assertions.assertThat(mapping.hosts()).containsExactly("example.org");
        Assertions.assertThat(mapping.users()).containsExactly(OTHER_USERNAME);
    }

    @Test
    void addingUserToRoleWithoutMappingCreatesMapping() {
        Assertions.assertThatThrownBy(() -> adapter.getMappingForRole(UNMAPPED_ROLE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(UNMAPPED_ROLE);

        assertUsersModified(adapter.removeUserFromRoleMapping(UNMAPPED_ROLE, USERNAME), "User not in mapping");

        assertUsersModified(adapter.addUserToRoleMapping(UNMAPPED_ROLE, USERNAME), "'alerting_read_access' created.");

        Assertions.assertThat(adapter.getMappingForRole(UNMAPPED_ROLE).users()).containsExactly(USERNAME);
    }

    private static void assertUsersModified(SecurityAdapter.MappingResponse response, String expected) {
        Assertions.assertThat(response)
                .extracting(SecurityAdapter.MappingResponse::message)
                .isEqualTo(expected);
    }
}
