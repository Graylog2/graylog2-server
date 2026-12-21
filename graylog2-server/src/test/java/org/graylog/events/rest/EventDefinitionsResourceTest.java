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
package org.graylog.events.rest;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.mongodb.client.model.Aggregates;
import com.mongodb.client.model.Field;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.ForbiddenException;
import org.apache.shiro.subject.Subject;
import org.assertj.core.api.Assertions;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;
import org.graylog.events.context.EventDefinitionContextService;
import org.graylog.events.notifications.EventNotificationSettings;
import org.graylog.events.processor.DBEventDefinitionService;
import org.graylog.events.processor.DefaultEventResolver;
import org.graylog.events.processor.EventDefinitionConfiguration;
import org.graylog.events.processor.EventDefinitionDto;
import org.graylog.events.processor.EventDefinitionHandler;
import org.graylog.events.processor.EventProcessorConfig;
import org.graylog.events.processor.EventProcessorEngine;
import org.graylog.plugins.views.startpage.recentActivities.RecentActivityService;
import org.graylog.security.UserContext;
import org.graylog.security.shares.EntitySharesService;
import org.graylog2.audit.AuditEventSender;
import org.graylog2.database.PaginatedList;
import org.graylog2.database.filtering.DbSortResolver;
import org.graylog2.plugin.database.users.User;
import org.graylog2.rest.models.SortOrder;
import org.graylog2.rest.resources.entities.AttributeSortSpec;
import org.graylog2.rest.resources.entities.EntityAttribute;
import org.graylog2.shared.security.RestPermissions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@MockitoSettings(strictness = Strictness.WARN)
@ExtendWith(MockitoExtension.class)
public class EventDefinitionsResourceTest {

    static String CONFIG_TYPE_1 = "type_1";
    static String CONFIG_TYPE_2 = "type_2";
    @Mock
    DBEventDefinitionService dbService;
    @Mock
    EventDefinitionHandler eventDefinitionHandler;
    @Mock
    EventDefinitionContextService contextService;
    @Mock
    RecentActivityService recentActivityService;
    @Mock
    EventProcessorEngine engine;
    @Mock
    EventProcessorConfig config1;
    @Mock
    EventProcessorConfig config2;
    @Mock
    AuditEventSender auditEventSender;
    @Mock
    ObjectMapper objectMapper;
    @Mock
    EntitySharesService entitySharesService;

    EventDefinitionsResource resource;
    Subject subject;

    @BeforeEach
    public void setup() {
        subject = mock(Subject.class);
        resource = new TestEventDefinitionsResource(subject);
        when(config1.type()).thenReturn(CONFIG_TYPE_1);
        when(config2.type()).thenReturn(CONFIG_TYPE_2);
    }

    @Test
    public void testUpdateUnmodifiableConfigType() {
        when(config1.isUserPresentable()).thenReturn(false);
        assertThrows(ForbiddenException.class, () ->
                resource.checkProcessorConfig(eventDefinitionDto(config1), eventDefinitionDto(config2)));
    }

    @Test
    public void testModifiableConfigType() {
        when(config1.isUserPresentable()).thenReturn(true);
        assertDoesNotThrow(() ->
                resource.checkProcessorConfig(eventDefinitionDto(config1), eventDefinitionDto(config2)));
    }

    @Test
    public void suggestTagsWithGlobalReadDoesNotEnumeratePermittedIds() {
        when(subject.isPermitted(RestPermissions.EVENT_DEFINITIONS_READ)).thenReturn(true);
        when(dbService.suggestTags(eq("ph"), eq(10))).thenReturn(List.of("phishing"));

        final var response = resource.suggestTags("ph", 10);

        Assertions.assertThat(response.tags()).containsExactly("phishing");
        verify(dbService, never()).findPermittedIds(any());
    }

    @Test
    public void suggestTagsWithoutGlobalReadEnumeratesAndPassesPermittedIds() {
        when(subject.isPermitted(RestPermissions.EVENT_DEFINITIONS_READ)).thenReturn(false);
        final var permittedId = new ObjectId();
        when(dbService.findPermittedIds(any())).thenReturn(List.of(permittedId));
        when(dbService.suggestTags(eq(""), eq(10), eq(List.of(permittedId))))
                .thenReturn(List.of("phishing"));

        final var response = resource.suggestTags("", 10);

        Assertions.assertThat(response.tags()).containsExactly("phishing");
        verify(dbService).findPermittedIds(any());
        verify(dbService).suggestTags(eq(""), eq(10), eq(List.of(permittedId)));
    }

    @Test
    public void suggestTagsWithoutGlobalReadAndNoPermittedIdsReturnsEmpty() {
        when(subject.isPermitted(RestPermissions.EVENT_DEFINITIONS_READ)).thenReturn(false);
        when(dbService.findPermittedIds(any())).thenReturn(List.of());
        when(dbService.suggestTags(eq(""), eq(10), eq(List.of()))).thenReturn(List.of());

        final var response = resource.suggestTags("", 10);

        Assertions.assertThat(response.tags()).isEmpty();
        verify(dbService).suggestTags(eq(""), eq(10), eq(List.of()));
    }

    @Test
    public void suggestTagsClampsLimitAboveMax() {
        when(subject.isPermitted(RestPermissions.EVENT_DEFINITIONS_READ)).thenReturn(true);
        when(dbService.suggestTags(eq(""), eq(100))).thenReturn(List.of());

        resource.suggestTags("", 99999);

        verify(dbService).suggestTags(eq(""), eq(100));
    }

    @Test
    public void duplicateWithoutReadPermissionOnDefinitionIsForbidden() {
        final String definitionId = "54e3deadbeefdeadbeefaffe";
        when(subject.isPermitted(RestPermissions.EVENT_DEFINITIONS_READ + ":" + definitionId)).thenReturn(false);

        assertThrows(ForbiddenException.class, () -> resource.duplicate(definitionId, mock(UserContext.class)));

        // The definition must not even be loaded when the caller lacks read access to it.
        verify(dbService, never()).get(any());
        verify(eventDefinitionHandler, never()).duplicate(any(), any());
    }

    @Test
    public void duplicateWithReadPermissionOnDefinitionSucceeds() {
        final String definitionId = "54e3deadbeefdeadbeefaffe";
        final EventDefinitionDto dto = eventDefinitionDto(config1);
        final User user = mock(User.class);
        final UserContext userContext = mock(UserContext.class);
        when(subject.isPermitted(RestPermissions.EVENT_DEFINITIONS_READ + ":" + definitionId)).thenReturn(true);
        when(dbService.get(definitionId)).thenReturn(Optional.of(dto));
        when(userContext.getUser()).thenReturn(user);

        resource.duplicate(definitionId, userContext);

        verify(eventDefinitionHandler).duplicate(dto, user);
    }

    @Test
    public void suggestTagsClampsLimitBelowOne() {
        when(subject.isPermitted(RestPermissions.EVENT_DEFINITIONS_READ)).thenReturn(true);
        when(dbService.suggestTags(eq(""), eq(1))).thenReturn(List.of());

        resource.suggestTags("", 0);

        verify(dbService).suggestTags(eq(""), eq(1));
    }

    @Test
    public void getPageMatchesDefinitionsHavingAnyOfTheFilteredTags() {
        when(subject.isPermitted(anyString())).thenReturn(true);
        when(contextService.contextFor(anyList()))
                .thenReturn(ImmutableMap.of(EventDefinitionContextService.SCHEDULER_KEY, ImmutableMap.of()));
        when(dbService.findPaginated(any(Bson.class), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PaginatedList<>(List.of(), 0, 1, 50));

        resource.getPage(1, 50, "", List.of("tags:phishing", "tags:exfil"), "title", SortOrder.ASCENDING);

        @SuppressWarnings("unchecked") final ArgumentCaptor<Predicate<EventDefinitionDto>> predicate =
                ArgumentCaptor.forClass(Predicate.class);
        verify(dbService).findPaginated(any(Bson.class), predicate.capture(), any(), anyInt(), anyInt());

        Assertions.assertThat(predicate.getValue().test(withTags("phishing"))).isTrue();
        Assertions.assertThat(predicate.getValue().test(withTags("exfil"))).isTrue();
        Assertions.assertThat(predicate.getValue().test(withTags("phishing", "exfil"))).isTrue();
        // A definition carrying one filtered tag matches even alongside unrelated tags.
        Assertions.assertThat(predicate.getValue().test(withTags("exfil", "malware"))).isTrue();
        Assertions.assertThat(predicate.getValue().test(withTags("malware"))).isFalse();
        Assertions.assertThat(predicate.getValue().test(withTags())).isFalse();
    }

    @Test
    public void getPageMatchesAnyOfTheFilteredTacticsTechniquesInMongo() {
        when(subject.isPermitted(anyString())).thenReturn(true);
        when(contextService.contextFor(anyList()))
                .thenReturn(ImmutableMap.of(EventDefinitionContextService.SCHEDULER_KEY, ImmutableMap.of()));
        when(dbService.findPaginated(any(Bson.class), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PaginatedList<>(List.of(), 0, 1, 50));

        resource.getPage(1, 50, "", List.of(), "title", SortOrder.ASCENDING);
        resource.getPage(1, 50, "", List.of("tactics_techniques:t1059", "tactics_techniques:TA0002"), "title", SortOrder.ASCENDING);

        final ArgumentCaptor<Bson> query = ArgumentCaptor.forClass(Bson.class);
        verify(dbService, times(2)).findPaginated(query.capture(), any(), any(), anyInt(), anyInt());

        // Lowercase input is normalized to the stored uppercase form.
        final Bson unfiltered = query.getAllValues().get(0);
        Assertions.assertThat(query.getAllValues().get(1).toBsonDocument()).isEqualTo(
                Filters.and(unfiltered, Filters.in(EventDefinitionDto.FIELD_TACTICS_TECHNIQUES, List.of("T1059", "TA0002"))).toBsonDocument());
    }

    @Test
    public void getPageCombinesTacticsTechniquesWithOtherFilters() {
        when(subject.isPermitted(anyString())).thenReturn(true);
        when(contextService.contextFor(anyList()))
                .thenReturn(ImmutableMap.of(EventDefinitionContextService.SCHEDULER_KEY, ImmutableMap.of()));
        when(dbService.findPaginated(any(Bson.class), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PaginatedList<>(List.of(), 0, 1, 50));

        resource.getPage(1, 50, "", List.of("status:ENABLED"), "title", SortOrder.ASCENDING);
        resource.getPage(1, 50, "", List.of("tactics_techniques:T1059", "tags:phishing", "status:ENABLED"), "title", SortOrder.ASCENDING);

        final ArgumentCaptor<Bson> query = ArgumentCaptor.forClass(Bson.class);
        @SuppressWarnings("unchecked") final ArgumentCaptor<Predicate<EventDefinitionDto>> predicate =
                ArgumentCaptor.forClass(Predicate.class);
        verify(dbService, times(2)).findPaginated(query.capture(), predicate.capture(), any(), anyInt(), anyInt());

        // The status filter stays in the DB query, tactics/techniques is ANDed onto it, and tags stay in the predicate.
        final Bson statusOnly = query.getAllValues().get(0);
        Assertions.assertThat(query.getAllValues().get(1).toBsonDocument()).isEqualTo(
                Filters.and(statusOnly, Filters.in(EventDefinitionDto.FIELD_TACTICS_TECHNIQUES, List.of("T1059"))).toBsonDocument());
        final Predicate<EventDefinitionDto> combined = predicate.getAllValues().get(1);
        Assertions.assertThat(combined.test(withTags("phishing"))).isTrue();
        Assertions.assertThat(combined.test(withTags("malware"))).isFalse();
    }

    @Test
    public void getPageRejectsInvalidTacticsTechniquesFilterValues() {
        final BadRequestException e = assertThrows(BadRequestException.class, () ->
                resource.getPage(1, 50, "", List.of("tactics_techniques:T1059", "tactics_techniques:not-an-id"), "title", SortOrder.ASCENDING));

        Assertions.assertThat(e.getMessage()).contains("NOT-AN-ID");
        verify(dbService, never()).findPaginated(any(Bson.class), any(), any(), anyInt(), anyInt());
    }

    @Test
    public void getPageAcceptsNonCanonicalTacticsTechniquesWhenValidationIsDisabled() {
        final EventDefinitionConfiguration configuration = mock(EventDefinitionConfiguration.class);
        when(configuration.isTacticsTechniquesValidationEnabled()).thenReturn(false);
        final EventDefinitionsResource unvalidatedResource = new TestEventDefinitionsResource(subject, configuration);
        when(subject.isPermitted(anyString())).thenReturn(true);
        when(contextService.contextFor(anyList()))
                .thenReturn(ImmutableMap.of(EventDefinitionContextService.SCHEDULER_KEY, ImmutableMap.of()));
        when(dbService.findPaginated(any(Bson.class), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PaginatedList<>(List.of(), 0, 1, 50));

        unvalidatedResource.getPage(1, 50, "", List.of(), "title", SortOrder.ASCENDING);
        unvalidatedResource.getPage(1, 50, "", List.of("tactics_techniques:custom-id"), "title", SortOrder.ASCENDING);

        final ArgumentCaptor<Bson> query = ArgumentCaptor.forClass(Bson.class);
        verify(dbService, times(2)).findPaginated(query.capture(), any(), any(), anyInt(), anyInt());
        Assertions.assertThat(query.getAllValues().get(1).toBsonDocument()).isEqualTo(
                Filters.and(query.getAllValues().get(0), Filters.in(EventDefinitionDto.FIELD_TACTICS_TECHNIQUES, List.of("CUSTOM-ID"))).toBsonDocument());
    }

    @Test
    public void getPageSearchesByIdUsingMongoIdField() {
        final String definitionId = "54e3deadbeefdeadbeefaffe";
        when(contextService.contextFor(anyList()))
                .thenReturn(ImmutableMap.of(EventDefinitionContextService.SCHEDULER_KEY, ImmutableMap.of()));
        when(dbService.findPaginated(any(Bson.class), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PaginatedList<>(List.of(), 0, 1, 50));

        resource.getPage(1, 50, "id:" + definitionId, List.of(), "title", SortOrder.ASCENDING);

        final ArgumentCaptor<Bson> query = ArgumentCaptor.forClass(Bson.class);
        verify(dbService).findPaginated(query.capture(), any(), any(), anyInt(), anyInt());

        Assertions.assertThat(query.getValue()).isEqualTo(
                Filters.and(Filters.and(Filters.or(Filters.eq("_id", new ObjectId(definitionId))))));
    }

    @Test
    public void getPageFiltersAndSortsByTheAttributesOfProviders() {
        final EntityAttribute attribute = EntityAttribute.builder().id("plugin_count").title("Plugin count")
                .filterable(true)
                .bsonFilterCreator((field, value) -> Filters.eq("plugin.field", value.getValue()))
                .sortSpec(new AttributeSortSpec(List.of(Aggregates.set(new Field<>("_sort_plugin_count", 1))),
                        "_sort_plugin_count", List.of(Aggregates.unset("_sort_plugin_count"))))
                .build();
        final EventDefinitionsResource resourceWithProvider = new TestEventDefinitionsResource(subject,
                new EventDefinitionConfiguration(), Set.of(() -> List.of(attribute)));
        when(contextService.contextFor(anyList()))
                .thenReturn(ImmutableMap.of(EventDefinitionContextService.SCHEDULER_KEY, ImmutableMap.of()));
        when(dbService.findPaginated(any(Bson.class), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PaginatedList<>(List.of(), 0, 1, 50));

        final var response = resourceWithProvider.getPage(1, 50, "", List.of("plugin_count:3"), "plugin_count", SortOrder.DESCENDING);

        final ArgumentCaptor<Bson> query = ArgumentCaptor.forClass(Bson.class);
        final ArgumentCaptor<DbSortResolver.ResolvedSort> sort = ArgumentCaptor.forClass(DbSortResolver.ResolvedSort.class);
        verify(dbService).findPaginated(query.capture(), any(), sort.capture(), anyInt(), anyInt());
        Assertions.assertThat(query.getValue()).isEqualTo(Filters.and(Filters.eq("plugin.field", "3")));
        Assertions.assertThat(sort.getValue().preSortStages()).isEqualTo(attribute.sortSpec().preSortStages());
        Assertions.assertThat(sort.getValue().sort()).isEqualTo(Sorts.descending("_sort_plugin_count"));
        Assertions.assertThat(sort.getValue().postSortStages()).isEqualTo(attribute.sortSpec().postSortStages());
        Assertions.assertThat(response.attributes()).last().isEqualTo(attribute);
    }

    static EventDefinitionDto withTags(String... tags) {
        return eventDefinitionDto(mock(EventProcessorConfig.class)).toBuilder()
                .id("54e3deadbeefdeadbeefaffe")
                .tags(ImmutableSet.copyOf(tags))
                .build();
    }

    static EventDefinitionDto eventDefinitionDto(EventProcessorConfig config) {
        return EventDefinitionDto.builder()
                .title("Test")
                .description("Test")
                .priority(1)
                .config(config)
                .keySpec(ImmutableList.of())
                .alert(false)
                .notificationSettings(EventNotificationSettings.builder()
                        .gracePeriodMs(60000)
                        .backlogSize(0)
                        .build())
                .build();
    }

    /**
     * Subclass of {@link EventDefinitionsResource} that returns a configurable Shiro {@link Subject}
     * so tests can stub permission checks. Mirrors the override pattern used in
     * {@code RestResourceBaseTest}.
     */
    private class TestEventDefinitionsResource extends EventDefinitionsResource {
        private final Subject subject;

        TestEventDefinitionsResource(Subject subject) {
            this(subject, new EventDefinitionConfiguration());
        }

        TestEventDefinitionsResource(Subject subject, EventDefinitionConfiguration configuration) {
            this(subject, configuration, Set.of());
        }

        TestEventDefinitionsResource(Subject subject, EventDefinitionConfiguration configuration,
                                     Set<EventDefinitionListAttributeProvider> attributeProviders) {
            super(dbService, eventDefinitionHandler, contextService, engine, recentActivityService,
                    auditEventSender, objectMapper, new DefaultEventResolver(), configuration,
                    entitySharesService, new org.graylog.events.processor.TacticsTechniquesValidator.NoOp(), attributeProviders);
            this.subject = subject;
        }

        @Override
        protected Subject getSubject() {
            return subject;
        }
    }
}
