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
package org.graylog.events.processor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.NamedType;
import com.google.common.collect.ImmutableList;
import com.mongodb.client.model.Aggregates;
import com.mongodb.client.model.Field;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import org.bson.Document;
import org.graylog.events.TestEventProcessorConfig;
import org.graylog.events.notifications.EventNotificationSettings;
import org.graylog.events.processor.storage.PersistToStreamsStorageHandler;
import org.graylog.plugins.views.search.searchfilters.db.IgnoreSearchFilters;
import org.graylog.security.entities.EntityRegistrar;
import org.graylog.testing.mongodb.MongoDBExtension;
import org.graylog.testing.mongodb.MongoDBTestService;
import org.graylog2.bindings.providers.MongoJackObjectMapperProvider;
import org.graylog2.database.MongoCollection;
import org.graylog2.database.MongoCollections;
import org.graylog2.database.PaginatedList;
import org.graylog2.database.entities.DefaultEntityScope;
import org.graylog2.database.entities.EntityScopeService;
import org.graylog2.database.filtering.DbSortResolver;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

@ExtendWith(MongoDBExtension.class)
class DBEventDefinitionServiceFindPaginatedTest {
    private static final String SORT_FIELD = "_sort_negated_priority";
    private static final DbSortResolver.ResolvedSort BY_NEGATED_PRIORITY = new DbSortResolver.ResolvedSort(
            List.of(Aggregates.set(new Field<>(SORT_FIELD, new Document("$multiply", List.of("$" + EventDefinitionDto.FIELD_PRIORITY, -1))))),
            Sorts.ascending(SORT_FIELD),
            List.of(Aggregates.unset(SORT_FIELD)));

    private MongoCollection<EventDefinitionDto> collection;
    private DBEventDefinitionService dbService;

    @BeforeEach
    void setUp(MongoDBTestService mongodb) {
        final ObjectMapper objectMapper = new ObjectMapperProvider().get();
        objectMapper.registerSubtypes(new NamedType(TestEventProcessorConfig.class, TestEventProcessorConfig.TYPE_NAME));
        objectMapper.registerSubtypes(new NamedType(PersistToStreamsStorageHandler.Config.class, PersistToStreamsStorageHandler.Config.TYPE_NAME));
        final MongoCollections mongoCollections = new MongoCollections(new MongoJackObjectMapperProvider(objectMapper), mongodb.mongoConnection());

        collection = mongoCollections.collection(DBEventDefinitionService.COLLECTION_NAME, EventDefinitionDto.class);
        dbService = new DBEventDefinitionService(mongoCollections,
                mock(DBEventProcessorStateService.class),
                mock(EntityRegistrar.class),
                new EntityScopeService(Set.of(new DefaultEntityScope())),
                new IgnoreSearchFilters());
    }

    @Test
    void sortsByTheValueTheSortStagesCompute() {
        insert("66a0000000000000000000a1", 1);
        insert("66a0000000000000000000a2", 3);
        insert("66a0000000000000000000a3", 2);

        final PaginatedList<EventDefinitionDto> page = dbService.findPaginated(Filters.empty(), definition -> true, BY_NEGATED_PRIORITY, 1, 10);

        assertThat(page).extracting(EventDefinitionDto::id)
                .containsExactly("66a0000000000000000000a2", "66a0000000000000000000a3", "66a0000000000000000000a1");
        assertThat(page.pagination().total()).isEqualTo(3);
    }

    private void insertAgainstTheOrderOfTheirIds() {
        insert("66a0000000000000000000a5", 1);
        insert("66a0000000000000000000a4", 1);
        insert("66a0000000000000000000a3", 1);
        insert("66a0000000000000000000a2", 1);
        insert("66a0000000000000000000a1", 1);
    }

    @Test
    void ordersEqualSortKeysByIdOnEveryPage() {
        insertAgainstTheOrderOfTheirIds();

        final List<String> ids = Stream.of(1, 2, 3)
                .flatMap(page -> dbService.findPaginated(Filters.empty(), definition -> true, BY_NEGATED_PRIORITY, page, 2).stream())
                .map(EventDefinitionDto::id)
                .toList();

        assertThat(ids).containsExactly("66a0000000000000000000a1", "66a0000000000000000000a2", "66a0000000000000000000a3",
                "66a0000000000000000000a4", "66a0000000000000000000a5");
    }

    @Test
    void ordersEqualTitlesByIdOnEveryPageOfSearchPaginated() {
        insertAgainstTheOrderOfTheirIds();

        final List<String> ids = Stream.of(1, 2, 3)
                .flatMap(page -> dbService.searchPaginated(Filters.empty(), definition -> true, Sorts.ascending(EventDefinitionDto.FIELD_TITLE), page, 2).stream())
                .map(EventDefinitionDto::id)
                .toList();

        assertThat(ids).containsExactly("66a0000000000000000000a1", "66a0000000000000000000a2", "66a0000000000000000000a3",
                "66a0000000000000000000a4", "66a0000000000000000000a5");
    }

    @Test
    void keepsASortThatAlreadyNamesTheId() {
        insertAgainstTheOrderOfTheirIds();

        final PaginatedList<EventDefinitionDto> page = dbService.findPaginated(Filters.empty(), definition -> true,
                new DbSortResolver.ResolvedSort(List.of(), Sorts.descending("_id"), List.of()), 1, 10);

        assertThat(page).extracting(EventDefinitionDto::id).containsExactly("66a0000000000000000000a5", "66a0000000000000000000a4",
                "66a0000000000000000000a3", "66a0000000000000000000a2", "66a0000000000000000000a1");
    }

    private void insert(String id, int priority) {
        collection.insertOne(EventDefinitionDto.builder()
                .id(id)
                .title("title")
                .description("description")
                .priority(priority)
                .alert(false)
                .keySpec(ImmutableList.of())
                .config(TestEventProcessorConfig.builder()
                        .message("message")
                        .searchWithinMs(1000)
                        .executeEveryMs(1000)
                        .build())
                .notificationSettings(EventNotificationSettings.withGracePeriod(0))
                .build());
    }
}
