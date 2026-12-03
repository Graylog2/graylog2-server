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
package org.graylog2.indexer.indexset.profile;

import jakarta.ws.rs.BadRequestException;
import org.graylog.testing.mongodb.MongoDBExtension;
import org.graylog2.database.MongoCollections;
import org.graylog2.database.MongoConnection;
import org.graylog2.database.entities.DefaultEntityScope;
import org.graylog2.database.entities.EntityScopeService;
import org.graylog2.events.ClusterEventBus;
import org.graylog2.indexer.fieldtypes.mapping.CustomMappingValidation;
import org.graylog2.indexer.indexset.CustomFieldMapping;
import org.graylog2.indexer.indexset.CustomFieldMappings;
import org.graylog2.indexer.indexset.IndexSetConfig;
import org.graylog2.indexer.indexset.MongoIndexSetService;
import org.graylog2.indexer.retention.strategies.DeletionRetentionStrategy;
import org.graylog2.indexer.retention.strategies.DeletionRetentionStrategyConfig;
import org.graylog2.indexer.rotation.strategies.MessageCountRotationStrategyConfig;
import org.graylog2.plugin.cluster.ClusterConfigService;
import org.graylog2.rest.models.tools.responses.PageListResponse;
import org.graylog2.streams.StreamService;
import org.joda.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

@ExtendWith(MongoDBExtension.class)
public class IndexFieldTypeProfileServiceTest {

    private IndexFieldTypeProfileService toTest;

    private IndexFieldTypeProfileUsagesService indexFieldTypeProfileUsagesService;

    private MongoIndexSetService mongoIndexSetService;

    @BeforeEach
    public void setUp(MongoCollections mongoCollections) {
        final MongoConnection mongoConnection = mongoCollections.mongoConnection();
        final EntityScopeService entityScopeService = new EntityScopeService(Set.of(new DefaultEntityScope()));
        mongoIndexSetService = new MongoIndexSetService(mongoCollections,
                mock(StreamService.class),
                mock(ClusterConfigService.class),
                mock(ClusterEventBus.class),
                entityScopeService
        );
        indexFieldTypeProfileUsagesService = new IndexFieldTypeProfileUsagesService(mongoConnection);
        toTest = new IndexFieldTypeProfileService(
                mongoCollections,
                indexFieldTypeProfileUsagesService,
                mongoIndexSetService,
                new CustomMappingValidation());
    }

    @Test
    public void testRetrievalWithUsages() {
        final IndexFieldTypeProfile profile1 = new IndexFieldTypeProfile("123400000000000000000001", "profile1", "profile1", new CustomFieldMappings());
        toTest.save(profile1);
        final IndexFieldTypeProfile profile2 = new IndexFieldTypeProfile("123400000000000000000002", "profile2", "profile2", new CustomFieldMappings());
        toTest.save(profile2);
        mongoIndexSetService.save(createIndexSetConfigForTest("000000000000000000000001",
                "Index set using profile 1",
                "123400000000000000000001"));
        mongoIndexSetService.save(createIndexSetConfigForTest("000000000000000000000011",
                "Another Index set using profile 1",
                "123400000000000000000001"));
        mongoIndexSetService.save(createIndexSetConfigForTest("000000000000000000000002",
                "Index set using profile 2",
                "123400000000000000000002"));


        final Optional<IndexFieldTypeProfileWithUsages> profile1WithUsages = toTest.getWithUsages("123400000000000000000001");
        assertTrue(profile1WithUsages.isPresent());
        assertEquals(
                new IndexFieldTypeProfileWithUsages(profile1, Set.of("000000000000000000000001", "000000000000000000000011")),
                profile1WithUsages.get()
        );
        final Optional<IndexFieldTypeProfileWithUsages> profile2WithUsages = toTest.getWithUsages("123400000000000000000002");
        assertTrue(profile2WithUsages.isPresent());
        assertEquals(
                new IndexFieldTypeProfileWithUsages(profile2, Set.of("000000000000000000000002")),
                profile2WithUsages.get()
        );
    }

    @Test
    public void testUpdate() {
        final IndexFieldTypeProfile profile = new IndexFieldTypeProfile("123400000000000000000001", "profile", "profile", new CustomFieldMappings());
        toTest.save(profile);

        final IndexFieldTypeProfile updatedProfile = new IndexFieldTypeProfile(profile.id(), "Changed!", "Changed!",
                new CustomFieldMappings(List.of(new CustomFieldMapping("field", "date"))));
        toTest.update(profile.id(), updatedProfile);

        assertEquals(updatedProfile, toTest.get(profile.id()).get());
    }

    @Test
    public void testAllProfilesRetrieval() {
        final IndexFieldTypeProfile profile1 = new IndexFieldTypeProfile("123400000000000000000001", "xx", "xxxxxx", new CustomFieldMappings());
        toTest.save(profile1);
        final IndexFieldTypeProfile profile2 = new IndexFieldTypeProfile("123400000000000000000002", "aa", "aaaaaa", new CustomFieldMappings());
        toTest.save(profile2);
        final IndexFieldTypeProfile profile3 = new IndexFieldTypeProfile("123400000000000000000003", "ax", "aaaxxxxx", new CustomFieldMappings());
        toTest.save(profile3);

        final List<IndexFieldTypeProfileIdAndName> all = toTest.getAll();

        assertEquals(List.of(
                        new IndexFieldTypeProfileIdAndName("123400000000000000000002", "aa"),
                        new IndexFieldTypeProfileIdAndName("123400000000000000000003", "ax"),
                        new IndexFieldTypeProfileIdAndName("123400000000000000000001", "xx")
                ),
                all);
    }

    @Test
    public void testPagination() {
        final IndexFieldTypeProfile profile1 = new IndexFieldTypeProfile("123400000000000000000001", "a", "aa", new CustomFieldMappings());
        toTest.save(profile1);
        final IndexFieldTypeProfile profile2 = new IndexFieldTypeProfile("123400000000000000000002", "b", "ab", new CustomFieldMappings());
        toTest.save(profile2);
        final IndexFieldTypeProfile profile3 = new IndexFieldTypeProfile("123400000000000000000003", "c", "c", new CustomFieldMappings());
        toTest.save(profile3);
        mongoIndexSetService.save(createIndexSetConfigForTest("000000000000000000000001",
                "Index set using profile 1",
                profile1.id()));


        PageListResponse<IndexFieldTypeProfileWithUsages> paginatedResponse = toTest.getPaginated("", List.of(), 1, 2, "name", "asc");

        verifyPaginationResponse(
                paginatedResponse,
                List.of(
                        new IndexFieldTypeProfileWithUsages(profile1, Set.of("000000000000000000000001")),
                        new IndexFieldTypeProfileWithUsages(profile2, Set.of())
                ),
                3
        );

        paginatedResponse = toTest.getPaginated("", List.of(), 2, 2, "name", "asc");

        verifyPaginationResponse(
                paginatedResponse,
                List.of(
                        new IndexFieldTypeProfileWithUsages(profile3, Set.of())
                ),
                3
        );

        paginatedResponse = toTest.getPaginated("description:a", List.of(), 1, 2, "description", "desc");

        verifyPaginationResponse(
                paginatedResponse,
                List.of(
                        new IndexFieldTypeProfileWithUsages(profile2, Set.of()),
                        new IndexFieldTypeProfileWithUsages(profile1, Set.of("000000000000000000000001"))
                ),
                2
        );

        paginatedResponse = toTest.getPaginated("description:a", List.of("name:a"), 1, 2, "description", "desc");

        verifyPaginationResponse(
                paginatedResponse,
                List.of(
                        new IndexFieldTypeProfileWithUsages(profile1, Set.of("000000000000000000000001"))
                ),
                1
        );

    }

    private void verifyPaginationResponse(final PageListResponse<IndexFieldTypeProfileWithUsages> paginatedResponse,
                                          final List<IndexFieldTypeProfileWithUsages> expectedProfiles,
                                          final long total
    ) {
        assertEquals(expectedProfiles.size(), paginatedResponse.elements().size());
        assertEquals(expectedProfiles, paginatedResponse.elements());
        assertEquals(total, paginatedResponse.total());
    }

    @Test
    public void testRetrievalWithIncorrectProfileIdReturnsEmptyOptional() {
        assertTrue(toTest.getWithUsages("hmm").isEmpty());
        assertTrue(toTest.get("hmm").isEmpty());
    }

    @Test
    public void testRemovalWithIncorrectProfileIdDoesNothing() {
        final int result = toTest.delete("hmm");
        assertEquals(0, result);
    }

    @Test
    public void testUpdateWithIncorrectProfileIdDoesNothing() {
        final boolean result = toTest.update("hmm", new IndexFieldTypeProfile(null, "Hmm", "Hmm", new CustomFieldMappings(List.of())));
        assertFalse(result);
    }

    @Test
    public void testSaveThrowsWhenProfileIsInvalid() {
        final IndexFieldTypeProfile profile = new IndexFieldTypeProfile(null, "profile", "profile",
                new CustomFieldMappings(List.of(new CustomFieldMapping("field", "wrong_type_that_causes_exception"))));

        assertThrows(BadRequestException.class, () -> toTest.save(profile));
    }

    @Test
    public void testUpdateThrowsWhenProfileIsInvalid() {
        final String profileId = "123400000000000000000001";
        final IndexFieldTypeProfile profile = new IndexFieldTypeProfile(profileId, "profile", "profile",
                new CustomFieldMappings(List.of(new CustomFieldMapping("field", "wrong_type_that_causes_exception"))));

        assertThrows(BadRequestException.class, () -> toTest.update(profileId, profile));
    }

    @Test
    public void testRemovalOfProfileRemovesItsUsagesInIndexSet() {
        toTest.save(new IndexFieldTypeProfile("123400000000000000000001", "profile1", "profile1", new CustomFieldMappings()));
        toTest.save(new IndexFieldTypeProfile("123400000000000000000002", "profile2", "profile2", new CustomFieldMappings()));
        mongoIndexSetService.save(createIndexSetConfigForTest("000000000000000000000001",
                "Index set using profile 1",
                "123400000000000000000001"));
        mongoIndexSetService.save(createIndexSetConfigForTest("000000000000000000000011",
                "Another Index set using profile 1",
                "123400000000000000000001"));
        mongoIndexSetService.save(createIndexSetConfigForTest("000000000000000000000002",
                "Index set using profile 2",
                "123400000000000000000002"));
        mongoIndexSetService.save(createIndexSetConfigForTest("000000000000000000000042",
                "Index set without profile",
                null));

        toTest.delete("123400000000000000000001");
        assertTrue(toTest.get("123400000000000000000001").isEmpty());

        verifyHasNoProfile("000000000000000000000001");//check if profile removed
        verifyHasNoProfile("000000000000000000000011");//check if profile removed
        verifyHasNoProfile("000000000000000000000042");//check if profile still empty, as before

        verifyHasProfile("000000000000000000000002", "123400000000000000000002");//check if other profile usages not affected

    }

    @Test
    public void testRejectsRemovalOfProfileNeededByIndexSetWithDisabledDynamicMapping() {
        toTest.save(new IndexFieldTypeProfile("123400000000000000000001", "profile1", "profile1", new CustomFieldMappings()));
        mongoIndexSetService.save(createIndexSetConfigForTest("000000000000000000000001",
                "Index set using profile 1",
                "123400000000000000000001"));
        mongoIndexSetService.save(createIndexSetConfigForTest("000000000000000000000011",
                "Index set relying on profile 1",
                "123400000000000000000001").toBuilder()
                .title("Relies on profile")
                .dynamicMappingDisabled(true)
                .build());

        final BadRequestException exception = assertThrows(BadRequestException.class,
                () -> toTest.delete("123400000000000000000001"));

        assertTrue(exception.getMessage().contains("disabled in index sets that use it: 1"));
        assertFalse(exception.getMessage().contains("Relies on profile"));
        assertTrue(toTest.get("123400000000000000000001").isPresent());
        verifyHasProfile("000000000000000000000001", "123400000000000000000001");
        verifyHasProfile("000000000000000000000011", "123400000000000000000001");
    }

    private void verifyHasNoProfile(final String indexSetId) {
        Optional<IndexSetConfig> indexSetConfig = mongoIndexSetService.get(indexSetId);
        assertTrue(indexSetConfig.isPresent());
        assertNull(indexSetConfig.get().fieldTypeProfile());
    }

    private void verifyHasProfile(final String indexSetId, final String profileId) {
        Optional<IndexSetConfig> indexSetConfig = mongoIndexSetService.get(indexSetId);
        assertTrue(indexSetConfig.isPresent());
        assertEquals(profileId, indexSetConfig.get().fieldTypeProfile());
    }


    private IndexSetConfig createIndexSetConfigForTest(final String id, final String description, final String profileId) {
        return IndexSetConfig.create(
                id,
                null,
                "title", description,
                true,
                true, "prefix_" + id, null, null,
                1, 0,
                MessageCountRotationStrategyConfig.class.getCanonicalName(),
                MessageCountRotationStrategyConfig.create(3),
                DeletionRetentionStrategy.class.getCanonicalName(),
                DeletionRetentionStrategyConfig.createDefault(),
                ZonedDateTime.now(ZoneId.systemDefault()),
                null, null, null,
                1, true,
                Duration.standardSeconds(5),
                new CustomFieldMappings(),
                profileId,
                null,
                null,
                null,
                null,
                null);
    }

}
