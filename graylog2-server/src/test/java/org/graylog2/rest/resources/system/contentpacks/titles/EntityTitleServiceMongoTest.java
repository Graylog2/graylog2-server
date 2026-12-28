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
package org.graylog2.rest.resources.system.contentpacks.titles;

import org.graylog.plugins.views.search.permissions.SearchUser;
import org.graylog.plugins.views.search.rest.TestSearchUser;
import org.graylog.testing.mongodb.MongoDBExtension;
import org.graylog.testing.mongodb.MongoDBTestService;
import org.graylog2.database.MongoCollections;
import org.graylog2.database.MongoConnection;
import org.graylog2.database.dbcatalog.DbEntitiesCatalog;
import org.graylog2.database.dbcatalog.DbEntityCatalogEntry;
import org.graylog2.rest.resources.system.contentpacks.titles.model.EntitiesTitleResponse;
import org.graylog2.rest.resources.system.contentpacks.titles.model.EntityIdentifier;
import org.graylog2.rest.resources.system.contentpacks.titles.model.EntityTitleRequest;
import org.graylog2.rest.resources.system.contentpacks.titles.model.EntityTitleResponse;
import org.graylog2.shared.security.EntityPermissionsUtils;
import org.graylog2.streams.StreamImpl;
import org.graylog2.users.UserImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.graylog2.rest.resources.system.contentpacks.titles.EntityTitleServiceImpl.TITLE_IF_NOT_PERMITTED;


@ExtendWith(MongoDBExtension.class)
public class EntityTitleServiceMongoTest {

    private EntityTitleService toTest;

    @BeforeEach
    public void setUp(MongoDBTestService mongoDBTestService) {
        DbEntitiesCatalog entitiesCatalog = new DbEntitiesCatalog(
                List.of(
                        new DbEntityCatalogEntry("streams", "title", StreamImpl.class, "streams:read", List.of("_id", "title", "categories")),
                        new DbEntityCatalogEntry("nodes", "node_id", StreamImpl.class, "nodes:read", List.of()),
                        new DbEntityCatalogEntry("users", "full_name", UserImpl.class, "users:read",
                                List.of("_id", "username", "email", "full_name"))
                )
        );
        mongoDBTestService.importFixture("fixture_for_title_retrieval_testing.json", EntityTitleServiceImpl.class);

        final MongoConnection connection = mongoDBTestService.mongoConnection();

        toTest = new EntityTitleServiceImpl(connection, entitiesCatalog, new EntityPermissionsUtils(entitiesCatalog));
    }

    @Test
    public void retrievesProperTitles() {
        //Ask for titles of 3 streams and 3 nodes
        EntityTitleRequest request = new EntityTitleRequest(
                List.of(
                        new EntityIdentifier("01020302e16f9a1d1f6b074a", "streams"),
                        new EntityIdentifier("01020302e16f9a1d1f6b074b", "streams"),
                        new EntityIdentifier("01020302e16f9a1d1f6b074c", "streams"),
                        new EntityIdentifier("01020302e16f9a1d1f6b0741", "nodes"),
                        new EntityIdentifier("01020302e16f9a1d1f6b0742", "nodes"),
                        new EntityIdentifier("01020302e000000000000000", "nodes")  //not existing one
                )
        );

        //user has permission for 2 streams and 1 nodes
        final SearchUser searchUser = TestSearchUser.builder()
                .allowStream("01020302e16f9a1d1f6b074a")
                .allowStream("01020302e16f9a1d1f6b074b")
                .allowNodeRead("01020302e16f9a1d1f6b0741")
                .build();

        final EntitiesTitleResponse response = toTest.getTitles(request, searchUser);

        assertThat(response.entities())
                .isNotNull()
                .hasSize(5)
                .contains(new EntityTitleResponse("01020302e16f9a1d1f6b074a", "streams", "Stream 1"))
                .contains(new EntityTitleResponse("01020302e16f9a1d1f6b074b", "streams", "Stream 2"))
                .contains(new EntityTitleResponse("01020302e16f9a1d1f6b074c", "streams", TITLE_IF_NOT_PERMITTED)) //not permitted
                .contains(new EntityTitleResponse("01020302e16f9a1d1f6b0741", "nodes", "Node Id 1"))
                .contains(new EntityTitleResponse("01020302e16f9a1d1f6b0742", "nodes", TITLE_IF_NOT_PERMITTED)); //not permitted

        assertThat(response.notPermitted())
                .isNotNull()
                .hasSize(2)
                .containsAll(List.of("01020302e16f9a1d1f6b074c", "01020302e16f9a1d1f6b0742"));

    }

    @Test
    public void doesNotLeakNonReadableDisplayFields() {
        //Request a user title built from the non-readable "password" field
        final EntityTitleRequest request = new EntityTitleRequest(
                List.of(
                        new EntityIdentifier("01020302e16f9a1d1f6b0751", "users",
                                null, null, List.of("password"), "{password}")
                )
        );

        //user is even permitted to read the requested user
        final SearchUser searchUser = TestSearchUser.builder()
                .allowUserRead("01020302e16f9a1d1f6b0751")
                .build();

        final EntitiesTitleResponse response = toTest.getTitles(request, searchUser);

        //the password hash must not leak into the title, despite the read permission
        assertThat(response.entities())
                .isNotNull()
                .hasSize(1)
                .contains(new EntityTitleResponse("01020302e16f9a1d1f6b0751", "users", TITLE_IF_NOT_PERMITTED));

        assertThat(response.notPermitted())
                .isNotNull()
                .containsExactly("01020302e16f9a1d1f6b0751");
    }

    @Test
    public void doesNotQueryOrLeakNonReadableArrayIdentifierFields() {
        //Look up users by an element of their non-readable "roles" array
        final EntityTitleRequest request = new EntityTitleRequest(
                List.of(
                        new EntityIdentifier("01020302e16f9a1d1f6b0761", "users", "roles", "STRING", null, null),
                        new EntityIdentifier("dashboards:read:secret-dashboard", "users", "permissions", "STRING", null, null)
                )
        );

        //user is even permitted to read the user that has this role and permission
        final SearchUser searchUser = TestSearchUser.builder()
                .allowUserRead("01020302e16f9a1d1f6b0751")
                .build();

        final EntitiesTitleResponse response = toTest.getTitles(request, searchUser);

        //only the requested values come back, never the matched user's arrays
        assertThat(response.entities())
                .isNotNull()
                .containsExactlyInAnyOrder(
                        new EntityTitleResponse("01020302e16f9a1d1f6b0761", "users", TITLE_IF_NOT_PERMITTED),
                        new EntityTitleResponse("dashboards:read:secret-dashboard", "users", TITLE_IF_NOT_PERMITTED));

        assertThat(response.notPermitted())
                .isNotNull()
                .containsExactlyInAnyOrder("01020302e16f9a1d1f6b0761", "dashboards:read:secret-dashboard");
    }

    @Test
    public void doesNotRevealWhetherNonReadableIdentifierFieldValuesExist() {
        final SearchUser searchUser = TestSearchUser.builder().build();

        final EntitiesTitleResponse matchingValue = toTest.getTitles(new EntityTitleRequest(List.of(
                new EntityIdentifier("deadbeefsecrethash", "users", "password", "STRING", null, null))), searchUser);
        final EntitiesTitleResponse nonMatchingValue = toTest.getTitles(new EntityTitleRequest(List.of(
                new EntityIdentifier("wronghash", "users", "password", "STRING", null, null))), searchUser);

        assertThat(matchingValue.entities())
                .containsExactly(new EntityTitleResponse("deadbeefsecrethash", "users", TITLE_IF_NOT_PERMITTED));
        assertThat(matchingValue.notPermitted()).containsExactly("deadbeefsecrethash");

        assertThat(nonMatchingValue.entities())
                .containsExactly(new EntityTitleResponse("wronghash", "users", TITLE_IF_NOT_PERMITTED));
        assertThat(nonMatchingValue.notPermitted()).containsExactly("wronghash");
    }

    @Test
    public void doesNotEchoArrayValuesOfReadableIdentifierFields() {
        //"categories" is readable, but it is an array, so the lookup matches on any of its elements
        final EntityTitleRequest request = new EntityTitleRequest(
                List.of(
                        new EntityIdentifier("category-a", "streams", "categories", "STRING", null, null)
                )
        );

        final SearchUser searchUser = TestSearchUser.builder()
                .allowStream("01020302e16f9a1d1f6b074c")
                .build();

        final EntitiesTitleResponse response = toTest.getTitles(request, searchUser);

        //the matched stream's whole array must not be returned as its id, only the requested value
        assertThat(response.entities())
                .containsExactly(new EntityTitleResponse("category-a", "streams", TITLE_IF_NOT_PERMITTED));
        assertThat(response.notPermitted()).containsExactly("category-a");
    }

    @Test
    public void doesNotRevealWhetherReadableIdentifierFieldValuesExistWithoutReadPermission() {
        //user has no permission to read any user
        final SearchUser searchUser = TestSearchUser.builder().build();

        final EntitiesTitleResponse existingUsername = toTest.getTitles(new EntityTitleRequest(List.of(
                new EntityIdentifier("jane", "users", "username", "STRING", null, null))), searchUser);
        final EntitiesTitleResponse missingUsername = toTest.getTitles(new EntityTitleRequest(List.of(
                new EntityIdentifier("john", "users", "username", "STRING", null, null))), searchUser);

        assertThat(existingUsername.entities())
                .containsExactly(new EntityTitleResponse("jane", "users", TITLE_IF_NOT_PERMITTED));
        assertThat(existingUsername.notPermitted()).containsExactly("jane");

        assertThat(missingUsername.entities())
                .containsExactly(new EntityTitleResponse("john", "users", TITLE_IF_NOT_PERMITTED));
        assertThat(missingUsername.notPermitted()).containsExactly("john");
    }

    @Test
    public void resolvesReadableIdentifierFieldValuesAndHidesTheRestInOneRequest() {
        final EntityTitleRequest request = new EntityTitleRequest(
                List.of(
                        new EntityIdentifier("jane", "users", "username", "STRING", null, null),
                        new EntityIdentifier("john", "users", "username", "STRING", null, null)
                )
        );

        final SearchUser searchUser = TestSearchUser.builder()
                .allowUserRead("01020302e16f9a1d1f6b0751")
                .build();

        final EntitiesTitleResponse response = toTest.getTitles(request, searchUser);

        assertThat(response.entities())
                .containsExactlyInAnyOrder(
                        new EntityTitleResponse("jane", "users", "Jane Doe"),
                        new EntityTitleResponse("john", "users", TITLE_IF_NOT_PERMITTED));
        assertThat(response.notPermitted()).containsExactly("john");
    }

    @Test
    public void resolvesTitleByReadableIdentifierField() {
        final EntityTitleRequest request = new EntityTitleRequest(
                List.of(
                        new EntityIdentifier("jane", "users", "username", "STRING", null, null)
                )
        );

        final SearchUser searchUser = TestSearchUser.builder()
                .allowUserRead("01020302e16f9a1d1f6b0751")
                .build();

        final EntitiesTitleResponse response = toTest.getTitles(request, searchUser);

        assertThat(response.entities())
                .containsExactly(new EntityTitleResponse("jane", "users", "Jane Doe"));
        assertThat(response.notPermitted()).isEmpty();
    }

    @Test
    public void checksPermissionsAgainstEntityIdInsteadOfIdentifierFieldValue() {
        final EntityTitleRequest request = new EntityTitleRequest(
                List.of(
                        new EntityIdentifier("jane", "users", "username", "STRING", null, null)
                )
        );

        //permission on an entity id that happens to equal the identifier value, not on the user's real id
        final SearchUser searchUser = TestSearchUser.builder()
                .allowUserRead("jane")
                .build();

        final EntitiesTitleResponse response = toTest.getTitles(request, searchUser);

        assertThat(response.entities())
                .containsExactly(new EntityTitleResponse("jane", "users", TITLE_IF_NOT_PERMITTED));
        assertThat(response.notPermitted()).containsExactly("jane");
    }

    @Test
    public void resolvesCompositeTitleFromReadableDisplayFields() {
        //Request a user title built from the readable "full_name" field
        final EntityTitleRequest request = new EntityTitleRequest(
                List.of(
                        new EntityIdentifier("01020302e16f9a1d1f6b0751", "users",
                                null, null, List.of("full_name"), "{full_name}")
                )
        );

        final SearchUser searchUser = TestSearchUser.builder()
                .allowUserRead("01020302e16f9a1d1f6b0751")
                .build();

        final EntitiesTitleResponse response = toTest.getTitles(request, searchUser);

        assertThat(response.entities())
                .isNotNull()
                .hasSize(1)
                .contains(new EntityTitleResponse("01020302e16f9a1d1f6b0751", "users", "Jane Doe"));

        assertThat(response.notPermitted())
                .isNotNull()
                .isEmpty();
    }
}
