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
import com.mongodb.client.model.Filters;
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
import org.graylog.events.processor.EventDefinition;
import org.graylog.events.processor.EventDefinitionConfiguration;
import org.graylog.events.processor.EventDefinitionDto;
import org.graylog.events.processor.EventDefinitionEnableChecks;
import org.graylog.events.processor.EventDefinitionHandler;
import org.graylog.events.processor.EventDefinitionNormalizers;
import org.graylog.events.processor.EventProcessorConfig;
import org.graylog.events.processor.EventProcessorEngine;
import org.graylog.plugins.views.startpage.recentActivities.RecentActivityService;
import org.graylog.security.UserContext;
import org.graylog.security.shares.CreateEntityRequest;
import org.graylog.security.shares.EntitySharesService;
import org.graylog2.audit.AuditEventSender;
import org.graylog2.database.PaginatedList;
import org.graylog2.plugin.database.users.User;
import org.graylog2.plugin.rest.ValidationResult;
import org.graylog2.rest.bulk.model.BulkOperationRequest;
import org.graylog2.rest.bulk.model.BulkOperationResponse;
import org.graylog2.rest.models.SortOrder;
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
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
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
        when(dbService.searchPaginated(any(Bson.class), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PaginatedList<>(List.of(), 0, 1, 50));

        resource.getPage(1, 50, "", List.of("tags:phishing", "tags:exfil"), "title", SortOrder.ASCENDING);

        @SuppressWarnings("unchecked") final ArgumentCaptor<Predicate<EventDefinitionDto>> predicate =
                ArgumentCaptor.forClass(Predicate.class);
        verify(dbService).searchPaginated(any(Bson.class), predicate.capture(), any(), anyInt(), anyInt());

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
        when(dbService.searchPaginated(any(Bson.class), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PaginatedList<>(List.of(), 0, 1, 50));

        resource.getPage(1, 50, "", List.of(), "title", SortOrder.ASCENDING);
        resource.getPage(1, 50, "", List.of("tactics_techniques:t1059", "tactics_techniques:TA0002"), "title", SortOrder.ASCENDING);

        final ArgumentCaptor<Bson> query = ArgumentCaptor.forClass(Bson.class);
        verify(dbService, times(2)).searchPaginated(query.capture(), any(), any(), anyInt(), anyInt());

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
        when(dbService.searchPaginated(any(Bson.class), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PaginatedList<>(List.of(), 0, 1, 50));

        resource.getPage(1, 50, "", List.of("status:ENABLED"), "title", SortOrder.ASCENDING);
        resource.getPage(1, 50, "", List.of("tactics_techniques:T1059", "tags:phishing", "status:ENABLED"), "title", SortOrder.ASCENDING);

        final ArgumentCaptor<Bson> query = ArgumentCaptor.forClass(Bson.class);
        @SuppressWarnings("unchecked") final ArgumentCaptor<Predicate<EventDefinitionDto>> predicate =
                ArgumentCaptor.forClass(Predicate.class);
        verify(dbService, times(2)).searchPaginated(query.capture(), predicate.capture(), any(), anyInt(), anyInt());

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
        verify(dbService, never()).searchPaginated(any(Bson.class), any(), any(), anyInt(), anyInt());
    }

    @Test
    public void getPageAcceptsNonCanonicalTacticsTechniquesWhenValidationIsDisabled() {
        final EventDefinitionConfiguration configuration = mock(EventDefinitionConfiguration.class);
        when(configuration.isTacticsTechniquesValidationEnabled()).thenReturn(false);
        final EventDefinitionsResource unvalidatedResource = new TestEventDefinitionsResource(subject, configuration);
        when(subject.isPermitted(anyString())).thenReturn(true);
        when(contextService.contextFor(anyList()))
                .thenReturn(ImmutableMap.of(EventDefinitionContextService.SCHEDULER_KEY, ImmutableMap.of()));
        when(dbService.searchPaginated(any(Bson.class), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PaginatedList<>(List.of(), 0, 1, 50));

        unvalidatedResource.getPage(1, 50, "", List.of(), "title", SortOrder.ASCENDING);
        unvalidatedResource.getPage(1, 50, "", List.of("tactics_techniques:custom-id"), "title", SortOrder.ASCENDING);

        final ArgumentCaptor<Bson> query = ArgumentCaptor.forClass(Bson.class);
        verify(dbService, times(2)).searchPaginated(query.capture(), any(), any(), anyInt(), anyInt());
        Assertions.assertThat(query.getAllValues().get(1).toBsonDocument()).isEqualTo(
                Filters.and(query.getAllValues().get(0), Filters.in(EventDefinitionDto.FIELD_TACTICS_TECHNIQUES, List.of("CUSTOM-ID"))).toBsonDocument());
    }

    @Test
    public void getPageSearchesByIdUsingMongoIdField() {
        final String definitionId = "54e3deadbeefdeadbeefaffe";
        when(contextService.contextFor(anyList()))
                .thenReturn(ImmutableMap.of(EventDefinitionContextService.SCHEDULER_KEY, ImmutableMap.of()));
        when(dbService.searchPaginated(any(Bson.class), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PaginatedList<>(List.of(), 0, 1, 50));

        resource.getPage(1, 50, "id:" + definitionId, List.of(), "title", SortOrder.ASCENDING);

        final ArgumentCaptor<Bson> query = ArgumentCaptor.forClass(Bson.class);
        verify(dbService).searchPaginated(query.capture(), any(), any(), anyInt(), anyInt());

        Assertions.assertThat(query.getValue()).isEqualTo(
                Filters.and(Filters.and(Filters.or(Filters.eq("_id", new ObjectId(definitionId))))));
    }

    @Test
    public void createNormalizesBeforeValidation() {
        // An empty title fails validation, so the save only succeeds if the normalizer runs first
        final EventDefinitionsResource normalizingResource = new TestEventDefinitionsResource(subject,
                new EventDefinitionConfiguration(),
                new EventDefinitionNormalizers(Set.of(dto -> dto.toBuilder().title("Normalized").build())));
        when(config1.validate(any(UserContext.class))).thenReturn(new ValidationResult());
        when(config1.validate(any(UserContext.class), any(), any())).thenReturn(new ValidationResult());
        when(eventDefinitionHandler.create(any(), any())).thenAnswer(invocation ->
                invocation.getArgument(0, EventDefinitionDto.class).toBuilder().id("54e3deadbeefdeadbeefaffe").build());
        final UserContext userContext = mock(UserContext.class);
        when(userContext.getUser()).thenReturn(mock(User.class));

        final var response = normalizingResource.create(true,
                CreateEntityRequest.create(eventDefinitionDto(config1).toBuilder().title("").build(), null), userContext);

        Assertions.assertThat(response.getStatus()).isEqualTo(200);
        verify(eventDefinitionHandler).create(argThat(dto -> dto.title().equals("Normalized")), any());
    }

    @Test
    public void validateChecksTheNormalizedDefinition() {
        final EventDefinitionsResource normalizingResource = new TestEventDefinitionsResource(subject,
                new EventDefinitionConfiguration(),
                new EventDefinitionNormalizers(Set.of(dto -> dto.toBuilder().config(config2).build())));
        when(config2.validate(any(UserContext.class))).thenReturn(new ValidationResult());
        when(config2.validate(any(UserContext.class), any(), any())).thenReturn(new ValidationResult());

        normalizingResource.validateEventDefinition(eventDefinitionDto(config1), mock(UserContext.class));

        verify(config2).validate(any(UserContext.class));
        verify(config1, never()).validate(any(UserContext.class));
    }

    @Test
    public void createWithScheduleRejectsDefinitionFailingTheEnableCheck() {
        final EventDefinitionsResource checkingResource = resourceWithCheck(new ValidationResult().addError("state", "Too many"));
        stubValidConfig();
        final UserContext userContext = userContext();

        final var response = checkingResource.create(true,
                CreateEntityRequest.create(eventDefinitionDto(config1), null), userContext);

        Assertions.assertThat(response.getStatus()).isEqualTo(400);
        Assertions.assertThat(((ValidationResult) response.getEntity()).getErrors())
                .containsEntry("state", List.of("Too many"));
        verify(eventDefinitionHandler, never()).create(any(), any());
        verify(eventDefinitionHandler, never()).createWithoutSchedule(any(), any());
    }

    @Test
    public void createWithoutScheduleStoresDefinitionFailingTheEnableCheckDisabled() {
        final EventDefinitionsResource checkingResource = resourceWithCheck(new ValidationResult().addError("state", "Too many"));
        stubValidConfig();
        when(eventDefinitionHandler.createWithoutSchedule(any(), any())).thenAnswer(invocation ->
                invocation.getArgument(0, EventDefinitionDto.class).toBuilder().id("54e3deadbeefdeadbeefaffe").build());
        final UserContext userContext = userContext();

        final var response = checkingResource.create(false,
                CreateEntityRequest.create(eventDefinitionDto(config1), null), userContext);

        Assertions.assertThat(response.getStatus()).isEqualTo(200);
        verify(eventDefinitionHandler).createWithoutSchedule(argThat(dto -> dto.state() == EventDefinition.State.DISABLED), any());
        verify(eventDefinitionHandler, never()).create(any(), any());
    }

    @Test
    public void updateWithScheduleRejectsDefinitionFailingTheEnableCheck() {
        final String definitionId = "54e3deadbeefdeadbeefaffe";
        final EventDefinitionsResource checkingResource = resourceWithCheck(new ValidationResult().addError("state", "Too many"));
        stubValidConfig();
        when(subject.isPermitted(anyString())).thenReturn(true);
        when(config1.isUserPresentable()).thenReturn(true);
        final EventDefinitionDto dto = eventDefinitionDto(config1).toBuilder().id(definitionId).build();
        when(dbService.get(definitionId)).thenReturn(Optional.of(dto));

        final var response = checkingResource.update(definitionId, true, dto, userContext());

        Assertions.assertThat(response.getStatus()).isEqualTo(400);
        Assertions.assertThat(((ValidationResult) response.getEntity()).getErrors())
                .containsEntry("state", List.of("Too many"));
        verify(eventDefinitionHandler, never()).update(any(), anyBoolean());
    }

    @Test
    public void updateWithoutScheduleStoresDefinitionFailingTheEnableCheckDisabled() {
        final String definitionId = "54e3deadbeefdeadbeefaffe";
        final EventDefinitionsResource checkingResource = resourceWithCheck(new ValidationResult().addError("state", "Too many"));
        stubValidConfig();
        when(subject.isPermitted(anyString())).thenReturn(true);
        when(config1.isUserPresentable()).thenReturn(true);
        final EventDefinitionDto dto = eventDefinitionDto(config1).toBuilder().id(definitionId).build();
        when(dbService.get(definitionId)).thenReturn(Optional.of(dto));
        when(eventDefinitionHandler.update(any(), anyBoolean())).thenAnswer(invocation -> invocation.getArgument(0));

        final var response = checkingResource.update(definitionId, false, dto, userContext());

        Assertions.assertThat(response.getStatus()).isEqualTo(200);
        verify(eventDefinitionHandler).update(argThat(updated -> updated.state() == EventDefinition.State.DISABLED), eq(false));
    }

    @Test
    public void scheduleRejectsDefinitionFailingTheEnableCheck() {
        final String definitionId = "54e3deadbeefdeadbeefaffe";
        final EventDefinitionsResource checkingResource = resourceWithCheck(new ValidationResult().addError("state", "Too many"));
        when(subject.isPermitted(anyString())).thenReturn(true);
        when(dbService.get(definitionId)).thenReturn(Optional.of(eventDefinitionDto(config1).toBuilder().id(definitionId).build()));

        final BadRequestException e = assertThrows(BadRequestException.class, () ->
                checkingResource.schedule(definitionId, userContext()));

        Assertions.assertThat(e.getMessage()).isEqualTo("Too many");
        verify(eventDefinitionHandler, never()).schedule(any());
    }

    @Test
    public void bulkScheduleReportsDefinitionsFailingTheEnableCheck() {
        final String passingId = "54e3deadbeefdeadbeef0001";
        final String failingId = "54e3deadbeefdeadbeef0002";
        final EventDefinitionsResource checkingResource = new TestEventDefinitionsResource(subject,
                new EventDefinitionConfiguration(), EventDefinitionNormalizers.none(),
                new EventDefinitionEnableChecks(Set.of(dto -> failingId.equals(dto.id())
                        ? new ValidationResult().addError("state", "Too many")
                        : new ValidationResult())));
        when(subject.isPermitted(anyString())).thenReturn(true);
        when(dbService.get(anyString())).thenAnswer(invocation ->
                Optional.of(eventDefinitionDto(config1).toBuilder().id(invocation.getArgument(0)).build()));

        final BulkOperationResponse response = checkingResource.bulkSchedule(
                new BulkOperationRequest(List.of(passingId, failingId)), userContext());

        Assertions.assertThat(response.successfullyPerformed()).isEqualTo(1);
        Assertions.assertThat(response.failures()).hasSize(1);
        Assertions.assertThat(response.failures().get(0).entityId()).isEqualTo(failingId);
        Assertions.assertThat(response.failures().get(0).failureExplanation()).isEqualTo("Too many");
        verify(eventDefinitionHandler).schedule(passingId);
        verify(eventDefinitionHandler, never()).schedule(failingId);
    }

    private EventDefinitionsResource resourceWithCheck(ValidationResult checkResult) {
        return new TestEventDefinitionsResource(subject, new EventDefinitionConfiguration(),
                EventDefinitionNormalizers.none(), new EventDefinitionEnableChecks(Set.of(dto -> checkResult)));
    }

    private void stubValidConfig() {
        when(config1.validate(any(UserContext.class))).thenReturn(new ValidationResult());
        when(config1.validate(any(UserContext.class), any(), any())).thenReturn(new ValidationResult());
    }

    private static UserContext userContext() {
        final UserContext userContext = mock(UserContext.class);
        when(userContext.getUser()).thenReturn(mock(User.class));
        return userContext;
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
            this(subject, configuration, EventDefinitionNormalizers.none());
        }

        TestEventDefinitionsResource(Subject subject, EventDefinitionConfiguration configuration, EventDefinitionNormalizers normalizers) {
            this(subject, configuration, normalizers, EventDefinitionEnableChecks.none());
        }

        TestEventDefinitionsResource(Subject subject, EventDefinitionConfiguration configuration,
                                     EventDefinitionNormalizers normalizers, EventDefinitionEnableChecks enableChecks) {
            super(dbService, eventDefinitionHandler, contextService, engine, recentActivityService,
                    auditEventSender, objectMapper, new DefaultEventResolver(), configuration,
                    entitySharesService, new org.graylog.events.processor.TacticsTechniquesValidator.NoOp(),
                    normalizers,
                    enableChecks);
            this.subject = subject;
        }

        @Override
        protected Subject getSubject() {
            return subject;
        }
    }
}
