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

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.NamedType;
import com.github.joschi.jadconfig.util.Duration;
import com.google.common.collect.ImmutableList;
import jakarta.inject.Provider;
import org.graylog.events.JobSchedulerTestClock;
import org.graylog.events.TestEventProcessorConfig;
import org.graylog.events.TestEventProcessorParameters;
import org.graylog.events.contentpack.entities.EventProcessorConfigEntity;
import org.graylog.events.notifications.EventNotificationExecutionJob;
import org.graylog.events.notifications.EventNotificationSettings;
import org.graylog.events.processor.storage.PersistToStreamsStorageHandler;
import org.graylog.plugins.views.search.searchfilters.db.IgnoreSearchFilters;
import org.graylog.scheduler.DBJobDefinitionService;
import org.graylog.scheduler.DBJobTriggerService;
import org.graylog.scheduler.JobDefinitionDto;
import org.graylog.scheduler.JobTriggerDto;
import org.graylog.scheduler.capabilities.SchedulerCapabilitiesService;
import org.graylog.scheduler.clock.JobSchedulerClock;
import org.graylog.scheduler.schedule.IntervalJobSchedule;
import org.graylog.scheduler.schedule.OnceJobSchedule;
import org.graylog.security.UserContext;
import org.graylog.security.entities.EntityRegistrar;
import org.graylog.security.shares.EntitySharesService;
import org.graylog.testing.mongodb.MongoDBExtension;
import org.graylog.testing.mongodb.MongoDBFixtures;
import org.graylog.testing.mongodb.MongoDBTestService;
import org.graylog2.bindings.providers.MongoJackObjectMapperProvider;
import org.graylog2.contentpacks.EntityDescriptorIds;
import org.graylog2.database.MongoCollections;
import org.graylog2.database.entities.DefaultEntityScope;
import org.graylog2.database.entities.EntityScope;
import org.graylog2.database.entities.EntityScopeService;
import org.graylog2.database.entities.source.EntitySource;
import org.graylog2.database.entities.source.EntitySourceService;
import org.graylog2.events.ClusterEventBus;
import org.graylog2.plugin.database.users.User;
import org.graylog2.plugin.indexer.searches.timeranges.AbsoluteRange;
import org.graylog2.plugin.indexer.searches.timeranges.TimeRange;
import org.graylog2.plugin.rest.ValidationResult;
import org.graylog2.plugin.system.NodeId;
import org.graylog2.plugin.system.SimpleNodeId;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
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
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@ExtendWith(MongoDBExtension.class)
@MockitoSettings(strictness = Strictness.WARN)
public class EventDefinitionHandlerTest {
    public final Set<EntityScope> ENTITY_SCOPES = Set.of(new DefaultEntityScope(), new TestEntityScope());

    @Mock
    private DBEventProcessorStateService stateService;
    private final NodeId nodeId = new SimpleNodeId("5ca1ab1e-0000-4000-a000-000000000000");

    @Mock
    private SchedulerCapabilitiesService schedulerCapabilitiesService;
    @Mock
    private ClusterEventBus clusterEventBus;
    @Mock
    private EntitySourceService entitySourceService;

    @Mock
    Provider<EntitySharesService> entitySharesServiceProvider;

    private EventDefinitionHandler handler;
    private JobSchedulerTestClock clock;
    private DBEventDefinitionService eventDefinitionService;
    private DBJobDefinitionService jobDefinitionService;
    private DBJobTriggerService jobTriggerService;

    @BeforeEach
    public void setUp(MongoDBTestService dbTestService) throws Exception {
        final ObjectMapper objectMapper = new ObjectMapperProvider().get();
        objectMapper.registerSubtypes(new NamedType(TestEventProcessorConfig.class, TestEventProcessorConfig.TYPE_NAME));
        objectMapper.registerSubtypes(new NamedType(TestEventProcessorParameters.class, TestEventProcessorParameters.TYPE_NAME));
        objectMapper.registerSubtypes(new NamedType(EventProcessorExecutionJob.Config.class, EventProcessorExecutionJob.TYPE_NAME));
        objectMapper.registerSubtypes(new NamedType(EventProcessorExecutionJob.Data.class, EventProcessorExecutionJob.TYPE_NAME));
        objectMapper.registerSubtypes(new NamedType(EventNotificationExecutionJob.Data.class, EventNotificationExecutionJob.TYPE_NAME));
        objectMapper.registerSubtypes(new NamedType(IntervalJobSchedule.class, IntervalJobSchedule.TYPE_NAME));
        objectMapper.registerSubtypes(new NamedType(OnceJobSchedule.class, OnceJobSchedule.TYPE_NAME));
        objectMapper.registerSubtypes(new NamedType(PersistToStreamsStorageHandler.Config.class, PersistToStreamsStorageHandler.Config.TYPE_NAME));
        objectMapper.registerSubtypes(new NamedType(TestLongRunningProcessorConfig.class, TestLongRunningProcessorConfig.TYPE_NAME));
        objectMapper.registerSubtypes(new NamedType(TestLongRunningJobConfig.class, TestLongRunningJobConfig.TYPE_NAME));

        final MongoJackObjectMapperProvider mapperProvider = new MongoJackObjectMapperProvider(objectMapper);
        final var mongoCollections = new MongoCollections(mapperProvider, dbTestService.mongoConnection());
        this.clock = new JobSchedulerTestClock(DateTime.now(DateTimeZone.UTC));
        this.eventDefinitionService = spy(new DBEventDefinitionService(mongoCollections, stateService, mock(EntityRegistrar.class), new EntityScopeService(ENTITY_SCOPES), new IgnoreSearchFilters()));
        this.jobDefinitionService = spy(new DBJobDefinitionService(mongoCollections, mapperProvider));
        this.jobTriggerService = spy(new DBJobTriggerService(mongoCollections, nodeId, clock, schedulerCapabilitiesService, Duration.minutes(5)));

        this.handler = handlerWith(EventDefinitionEnableChecks.none());
    }

    private EventDefinitionHandler handlerWith(EventDefinitionEnableChecks enableChecks) {
        return new EventDefinitionHandler(eventDefinitionService, jobDefinitionService, jobTriggerService, entitySharesServiceProvider, clock, clusterEventBus, entitySourceService, enableChecks);
    }

    private static EventDefinitionDto newDefinition() {
        return EventDefinitionDto.builder()
                .title("Test")
                .description("A test event definition")
                .config(TestEventProcessorConfig.builder()
                        .message("This is a test event processor")
                        .searchWithinMs(300000)
                        .executeEveryMs(60001)
                        .build())
                .priority(3)
                .alert(false)
                .notificationSettings(EventNotificationSettings.withGracePeriod(60000))
                .keySpec(ImmutableList.of("a", "b"))
                .notifications(ImmutableList.of())
                .build();
    }

    @Test
    public void createRejectsDefinitionFailingTheEnableCheck() {
        final EventDefinitionHandler checkingHandler = handlerWith(new EventDefinitionEnableChecks(Set.of(dto ->
                new ValidationResult().addError("state", "Too many"))));

        assertThatThrownBy(() -> checkingHandler.create(newDefinition(), Optional.empty()))
                .isInstanceOf(EventDefinitionEnableException.class)
                .hasMessage("Too many")
                .satisfies(e -> assertThat(((EventDefinitionEnableException) e).validationResult().getErrors())
                        .containsEntry("state", List.of("Too many")));
        try (var definitions = eventDefinitionService.streamAll(); var jobs = jobDefinitionService.streamAll()) {
            assertThat(definitions.count()).isZero();
            assertThat(jobs.count()).isZero();
        }
    }

    @Test
    public void scheduleRejectsDefinitionFailingTheEnableCheck() {
        final EventDefinitionDto stored = handler.createWithoutSchedule(newDefinition(), Optional.empty());
        final EventDefinitionHandler checkingHandler = handlerWith(new EventDefinitionEnableChecks(Set.of(dto ->
                new ValidationResult().addError("state", "Too many"))));

        assertThatThrownBy(() -> checkingHandler.schedule(stored.id()))
                .isInstanceOf(EventDefinitionEnableException.class)
                .hasMessage("Too many");
        assertThat(jobDefinitionService.getByConfigField("event_definition_id", stored.id())).isEmpty();
    }

    @Test
    public void updateWithScheduleRejectsDefinitionFailingTheEnableCheck() {
        final EventDefinitionDto stored = handler.createWithoutSchedule(newDefinition(), Optional.empty());
        final EventDefinitionHandler checkingHandler = handlerWith(new EventDefinitionEnableChecks(Set.of(dto ->
                new ValidationResult().addError("state", "Too many"))));
        final EventDefinitionDto renamed = stored.toBuilder().title("Renamed").build();

        assertThatThrownBy(() -> checkingHandler.update(renamed, true))
                .isInstanceOf(EventDefinitionEnableException.class);
        assertThat(eventDefinitionService.get(stored.id())).get().extracting(EventDefinitionDto::title).isEqualTo("Test");

        assertThat(checkingHandler.update(renamed, false).title()).isEqualTo("Renamed");
    }

    @Test
    public void create() {
        final EventDefinitionDto newDto = EventDefinitionDto.builder()
                .title("Test")
                .description("A test event definition")
                .config(TestEventProcessorConfig.builder()
                        .message("This is a test event processor")
                        .searchWithinMs(300000)
                        .executeEveryMs(60001)
                        .build())
                .priority(3)
                .alert(false)
                .notificationSettings(EventNotificationSettings.withGracePeriod(60000))
                .keySpec(ImmutableList.of("a", "b"))
                .notifications(ImmutableList.of())
                .build();

        final EventDefinitionDto dto = handler.create(newDto, Optional.empty());

        // Handler should create the event definition
        assertThat(eventDefinitionService.get(dto.id())).isPresent();

        final Optional<JobDefinitionDto> jobDefinition = jobDefinitionService.getByConfigField("event_definition_id", dto.id());

        // Handler also should create the job definition for the event definition/processor
        assertThat(jobDefinition).isPresent().get().satisfies(definition -> {
            assertThat(definition.title()).isEqualTo("Test");
            assertThat(definition.description()).isEqualTo("A test event definition");
            assertThat(definition.config()).isInstanceOf(EventProcessorExecutionJob.Config.class);

            final EventProcessorExecutionJob.Config config = (EventProcessorExecutionJob.Config) definition.config();


            assertThat(config.processingWindowSize()).isEqualTo(300000);
            assertThat(config.processingHopSize()).isEqualTo(60001);
        });

        // And the handler should also create a job trigger for the created job definition
        final Optional<JobTriggerDto> jobTrigger = jobTriggerService.nextRunnableTrigger();

        assertThat(jobTrigger).isPresent().get().satisfies(trigger -> {
            assertThat(trigger.jobDefinitionId()).isEqualTo(jobDefinition.get().id());
            assertThat(trigger.schedule()).isInstanceOf(IntervalJobSchedule.class);

            final IntervalJobSchedule schedule = (IntervalJobSchedule) trigger.schedule();

            assertThat(schedule.interval()).isEqualTo(60001);
            assertThat(schedule.unit()).isEqualTo(TimeUnit.MILLISECONDS);
        });
    }

    @Test
    public void duplicate() {
        EntitySharesService entitySharesService = mock(EntitySharesService.class);
        when(entitySharesServiceProvider.get()).thenReturn(entitySharesService);
        final EventDefinitionDto newDto = EventDefinitionDto.builder()
                .title("Test")
                .description("A test event definition")
                .config(TestEventProcessorConfig.builder()
                        .message("This is a test event processor")
                        .searchWithinMs(300000)
                        .executeEveryMs(60001)
                        .build())
                .priority(3)
                .state(EventDefinition.State.ENABLED)
                .scope(TestEntityScope.NAME)
                .alert(false)
                .notificationSettings(EventNotificationSettings.withGracePeriod(60000))
                .keySpec(ImmutableList.of("a", "b"))
                .notifications(ImmutableList.of())
                .matchedAt(DateTime.now(DateTimeZone.UTC))
                .build();

        final var existingEvent = eventDefinitionService.save(newDto);
        assertThat(existingEvent.matchedAt()).isNotNull();

        final var duplicated = handler.duplicate(existingEvent, mock(User.class));
        final var saved = eventDefinitionService.get(duplicated.id()).get();

        assertThat(saved.title()).startsWith("COPY-");
        assertThat(saved.scope()).isEqualTo(DefaultEntityScope.NAME);
        assertThat(saved.state()).isEqualTo(EventDefinition.State.DISABLED);
        assertThat(duplicated.matchedAt()).isNull();
        assertThat(saved.matchedAt()).isNull();

        assertThat(jobDefinitionService.getByConfigField("event_definition_id", saved.id())).isNotPresent();

        // Validate that the source information with the parentId is saved.
        ArgumentCaptor<EntitySource> captor = ArgumentCaptor.forClass(EntitySource.class);
        verify(entitySourceService, times(1)).create(captor.capture());
        EntitySource captured = captor.getValue();
        assertThat(captured.entityType()).isEqualTo(EntitySource.EVENT_DEFINITION_TYPE);
        assertThat(captured.entityId()).isEqualTo(duplicated.id());
        assertThat(captured.parentId()).contains(existingEvent.id());
    }

    @Test
    public void createWithoutSchedule() {
        final EventDefinitionDto newDto = EventDefinitionDto.builder()
                .title("Test")
                .description("A test event definition")
                .config(TestEventProcessorConfig.builder()
                        .message("This is a test event processor")
                        .searchWithinMs(300000)
                        .executeEveryMs(60001)
                        .build())
                .priority(3)
                .alert(false)
                .notificationSettings(EventNotificationSettings.withGracePeriod(60000))
                .keySpec(ImmutableList.of("a", "b"))
                .notifications(ImmutableList.of())
                .build();

        final EventDefinitionDto dto = handler.createWithoutSchedule(newDto, Optional.empty());

        // Handler should create the event definition
        assertThat(eventDefinitionService.get(dto.id())).isPresent();

        // Handler should NOT create a job definition for the event definition/processor
        assertThat(jobDefinitionService.getByConfigField("event_definition_id", dto.id())).isNotPresent();

        // And the handler should also NOT create a job trigger for the created job definition
        assertThat(jobTriggerService.nextRunnableTrigger()).isNotPresent();
    }

    @Test
    public void testEventSummaryTemplateHandling() {
        EventDefinitionDto dtoToSave = EventDefinitionDto.builder()
                .title("Test")
                .eventSummaryTemplate(" ")
                .description("A test event definition")
                .config(TestEventProcessorConfig.builder()
                        .message("This is a test event processor")
                        .searchWithinMs(300000)
                        .executeEveryMs(60001)
                        .build())
                .priority(3)
                .alert(false)
                .notificationSettings(EventNotificationSettings.withGracePeriod(60000))
                .keySpec(ImmutableList.of("a", "b"))
                .notifications(ImmutableList.of())
                .build();

        EventDefinitionDto savedDto = handler.create(dtoToSave, Optional.empty());
        assertThat(savedDto.eventSummaryTemplate()).isNull();

        dtoToSave = dtoToSave.toBuilder().eventSummaryTemplate("\tTitle with whitespace   ").build();
        savedDto = handler.create(dtoToSave, Optional.empty());
        assertThat(savedDto.eventSummaryTemplate()).isEqualTo("Title with whitespace");
    }

    @Test
    @MongoDBFixtures("event-processors.json")
    public void update() {
        final String newTitle = "A NEW TITLE " + DateTime.now(DateTimeZone.UTC);
        final String newDescription = "A NEW DESCRIPTION " + DateTime.now(DateTimeZone.UTC);

        final EventDefinitionDto existingDto = eventDefinitionService.get("54e3deadbeefdeadbeef0000").orElse(null);
        final JobDefinitionDto existingJobDefinition = jobDefinitionService.get("54e3deadbeefdeadbeef0001").orElse(null);
        final JobTriggerDto existingTrigger = jobTriggerService.get("54e3deadbeefdeadbeef0002").orElse(null);
        final TestEventProcessorConfig existingConfig = (TestEventProcessorConfig) existingDto.config();
        final TestEventProcessorConfig newConfig = existingConfig.toBuilder()
                .executeEveryMs(550000)
                .searchWithinMs(800000)
                .build();

        assertThat(existingDto).isNotNull();
        assertThat(existingJobDefinition).isNotNull();
        assertThat(existingTrigger).isNotNull();

        final EventDefinitionDto updatedDto = existingDto.toBuilder()
                .title(newTitle)
                .description(newDescription)
                .config(newConfig)
                .build();

        assertThat(handler.update(updatedDto, true)).isNotEqualTo(existingDto);

        assertThat(eventDefinitionService.get(existingDto.id())).isPresent().get().satisfies(dto -> {
            assertThat(dto.id()).isEqualTo(existingDto.id());
            assertThat(dto.title()).isEqualTo(newTitle);
            assertThat(dto.description()).isEqualTo(newDescription);
        });

        // Test that the schedule is updated to the new config
        final JobDefinitionDto newJobDefinition = jobDefinitionService.get("54e3deadbeefdeadbeef0001").orElseThrow(AssertionError::new);
        assertThat(newJobDefinition.title()).isEqualTo(newTitle);
        assertThat(newJobDefinition.description()).isEqualTo(newDescription);
        assertThat(((EventProcessorExecutionJob.Config) newJobDefinition.config()).processingHopSize()).isEqualTo(550000);
        assertThat(((EventProcessorExecutionJob.Config) newJobDefinition.config()).processingWindowSize()).isEqualTo(800000);

        // Test if the EventDefinition update removed the old trigger data
        // and reset the job definition timerange to the new parameters
        final EventProcessorExecutionJob.Config newJobConfig = (EventProcessorExecutionJob.Config) newJobDefinition.config();
        final TimeRange newTimeRange = newJobConfig.parameters().timerange();
        assertThat(newTimeRange.getFrom()).isEqualTo(clock.nowUTC().minus(newConfig.searchWithinMs()));
        assertThat(newTimeRange.getTo()).isEqualTo(clock.nowUTC());

        assertThat(jobTriggerService.get("54e3deadbeefdeadbeef0002")).isPresent().get().satisfies(trigger -> {
            assertThat(trigger.data()).isEmpty();
            assertThat(trigger.nextTime()).isEqualTo(clock.nowUTC());
        });
        verify(clusterEventBus, times(1)).post(new EventDefinitionUpdated(existingDto.id()));
    }

    @Test
    @MongoDBFixtures("event-processors.json")
    public void updateWithSchedulingDisabled() {
        final String newTitle = "A NEW TITLE " + DateTime.now(DateTimeZone.UTC);
        final String newDescription = "A NEW DESCRIPTION " + DateTime.now(DateTimeZone.UTC);

        final EventDefinitionDto existingDto = eventDefinitionService.get("54e3deadbeefdeadbeef0000").orElse(null);
        final JobDefinitionDto existingJobDefinition = jobDefinitionService.get("54e3deadbeefdeadbeef0001").orElse(null);
        final JobTriggerDto existingTrigger = jobTriggerService.get("54e3deadbeefdeadbeef0002").orElse(null);
        final TestEventProcessorConfig existingConfig = (TestEventProcessorConfig) existingDto.config();
        final TestEventProcessorConfig newConfig = existingConfig.toBuilder()
                .executeEveryMs(550000)
                .searchWithinMs(800000)
                .build();

        assertThat(existingDto).isNotNull();
        assertThat(existingJobDefinition).isNotNull();
        assertThat(existingTrigger).isNotNull();

        final EventDefinitionDto updatedDto = existingDto.toBuilder()
                .title(newTitle)
                .description(newDescription)
                .config(newConfig)
                .build();

        assertThat(handler.update(updatedDto, false)).isNotEqualTo(existingDto);

        assertThat(eventDefinitionService.get(existingDto.id())).isPresent().get().satisfies(dto -> {
            assertThat(dto.id()).isEqualTo(existingDto.id());
            assertThat(dto.title()).isEqualTo(newTitle);
            assertThat(dto.description()).isEqualTo(newDescription);
        });

        assertThat(jobDefinitionService.get("54e3deadbeefdeadbeef0001")).isNotPresent();
        assertThat(jobTriggerService.get("54e3deadbeefdeadbeef0002")).isNotPresent();
    }

    @Test
    @MongoDBFixtures("event-processors-without-schedule.json")
    public void updateWithSchedulingReEnabled() {
        final String newTitle = "A NEW TITLE " + DateTime.now(DateTimeZone.UTC);
        final String newDescription = "A NEW DESCRIPTION " + DateTime.now(DateTimeZone.UTC);

        final EventDefinitionDto existingDto = eventDefinitionService.get("54e3deadbeefdeadbeef0000").orElse(null);
        final TestEventProcessorConfig existingConfig = (TestEventProcessorConfig) existingDto.config();
        final TestEventProcessorConfig newConfig = existingConfig.toBuilder()
                .executeEveryMs(550000)
                .searchWithinMs(800000)
                .build();

        assertThat(existingDto).isNotNull();

        final EventDefinitionDto updatedDto = existingDto.toBuilder()
                .title(newTitle)
                .description(newDescription)
                .config(newConfig)
                .build();

        assertThat(handler.update(updatedDto, true)).isNotEqualTo(existingDto);

        assertThat(eventDefinitionService.get(existingDto.id())).isPresent().get().satisfies(dto -> {
            assertThat(dto.id()).isEqualTo(existingDto.id());
            assertThat(dto.title()).isEqualTo(newTitle);
            assertThat(dto.description()).isEqualTo(newDescription);
        });

        final JobDefinitionDto newJobDefinition = jobDefinitionService.getByConfigField("event_definition_id", existingDto.id())
                .orElseThrow(AssertionError::new);
        assertThat(newJobDefinition.title()).isEqualTo(newTitle);
        assertThat(newJobDefinition.description()).isEqualTo(newDescription);
        assertThat(((EventProcessorExecutionJob.Config) newJobDefinition.config()).processingHopSize()).isEqualTo(550000);

        assertThat(jobTriggerService.getOneForJob(newJobDefinition.id()))
                .isPresent()
                .hasValueSatisfying(trigger -> {
                    final IntervalJobSchedule schedule = (IntervalJobSchedule) trigger.schedule();
                    assertThat(schedule.interval()).isEqualTo(550000);
                });
    }

    @Test
    @MongoDBFixtures("event-processors.json")
    public void updateWithErrors() {
        final String newTitle = "A NEW TITLE " + DateTime.now(DateTimeZone.UTC);
        final String newDescription = "A NEW DESCRIPTION " + DateTime.now(DateTimeZone.UTC);

        final EventDefinitionDto existingDto = eventDefinitionService.get("54e3deadbeefdeadbeef0000").orElse(null);
        final JobDefinitionDto existingJobDefinition = jobDefinitionService.get("54e3deadbeefdeadbeef0001").orElse(null);
        final JobTriggerDto existingTrigger = jobTriggerService.get("54e3deadbeefdeadbeef0002").orElse(null);

        assertThat(existingDto).isNotNull();
        assertThat(existingJobDefinition).isNotNull();
        assertThat(existingTrigger).isNotNull();

        final EventDefinitionDto updatedDto = existingDto.toBuilder()
                .title(newTitle)
                .description(newDescription)
                .build();


        // Reset all before doing new stubs
        reset(eventDefinitionService);
        reset(jobDefinitionService);
        reset(jobTriggerService);

        doThrow(new NullPointerException("yolo2")).when(jobDefinitionService).save(any());

        assertThatCode(() -> handler.update(updatedDto, true))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("yolo2");

        assertThat(eventDefinitionService.get(existingDto.id())).isPresent().get().satisfies(dto -> {
            assertThat(dto.id()).isEqualTo(existingDto.id());
            assertThat(dto.title()).isEqualTo(existingDto.title());
            assertThat(dto.description()).isEqualTo(existingDto.description());
        });

        assertThat(jobDefinitionService.get("54e3deadbeefdeadbeef0001")).isPresent().get().satisfies(definition -> {
            assertThat(definition.title()).isEqualTo(existingJobDefinition.title());
            assertThat(definition.description()).isEqualTo(existingJobDefinition.description());
        });

        // Reset all before doing new stubs
        reset(eventDefinitionService);
        reset(jobDefinitionService);
        reset(jobTriggerService);

        doThrow(new NullPointerException("yolo3")).when(jobTriggerService).update(any());

        assertThatCode(() -> handler.update(updatedDto, true))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("yolo3");

        assertThat(eventDefinitionService.get(existingDto.id())).isPresent().get().satisfies(dto -> {
            assertThat(dto.id()).isEqualTo(existingDto.id());
            assertThat(dto.title()).isEqualTo(existingDto.title());
            assertThat(dto.description()).isEqualTo(existingDto.description());
        });

        assertThat(jobDefinitionService.get("54e3deadbeefdeadbeef0001")).isPresent().get().satisfies(definition -> {
            assertThat(definition.title()).isEqualTo(existingJobDefinition.title());
            assertThat(definition.description()).isEqualTo(existingJobDefinition.description());
        });
        verify(clusterEventBus, times(0)).post(new EventDefinitionUpdated(existingDto.id()));
    }

    @Test
    @MongoDBFixtures("event-processors.json")
    public void delete() {
        assertThat(eventDefinitionService.get("54e3deadbeefdeadbeef0000")).isPresent();
        assertThat(jobDefinitionService.get("54e3deadbeefdeadbeef0001")).isPresent();
        assertThat(jobTriggerService.get("54e3deadbeefdeadbeef0002")).isPresent();

        assertThat(handler.delete("54e3deadbeefdeadbeef0000")).isTrue();
        verify(clusterEventBus, times(1)).post(new EventDefinitionDeleted("54e3deadbeefdeadbeef0000"));
        verify(entitySourceService, times(1)).deleteByEntityId("54e3deadbeefdeadbeef0000");

        assertThat(eventDefinitionService.get("54e3deadbeefdeadbeef0000")).isNotPresent();
        assertThat(jobDefinitionService.get("54e3deadbeefdeadbeef0001")).isNotPresent();
        assertThat(jobTriggerService.get("54e3deadbeefdeadbeef0002")).isNotPresent();
    }

    @Test
    @MongoDBFixtures("event-processors.json")
    public void deleteDoesNotPostEventWhenDeleteIsRefused() {
        doThrow(new IllegalArgumentException("refused")).when(eventDefinitionService).deleteUnregister("54e3deadbeefdeadbeef0000");

        assertThatThrownBy(() -> handler.delete("54e3deadbeefdeadbeef0000"))
                .isInstanceOf(IllegalArgumentException.class);

        verify(clusterEventBus, never()).post(any(EventDefinitionDeleted.class));
        assertThat(eventDefinitionService.get("54e3deadbeefdeadbeef0000")).isPresent();
    }

    @Test
    @MongoDBFixtures("event-processors.json")
    public void deleteDoesNotPostEventWhenNothingWasDeleted() {
        doReturn(0L).when(eventDefinitionService).deleteUnregister("54e3deadbeefdeadbeef0000");

        assertThat(handler.delete("54e3deadbeefdeadbeef0000")).isFalse();

        verify(clusterEventBus, never()).post(any(EventDefinitionDeleted.class));
    }

    @Test
    @MongoDBFixtures("event-processors-without-schedule.json")
    @SuppressWarnings("MustBeClosedChecker")
    public void schedule() {
        assertThat(eventDefinitionService.get("54e3deadbeefdeadbeef0000")).isPresent();
        assertThat(jobDefinitionService.streamAll().count()).isEqualTo(0);
        try (var stream = jobTriggerService.streamAll()) {
            assertThat(stream).isEmpty();
        }

        handler.schedule("54e3deadbeefdeadbeef0000");

        assertThat(eventDefinitionService.get("54e3deadbeefdeadbeef0000")).isPresent();

        assertThat(jobDefinitionService.getByConfigField("event_definition_id", "54e3deadbeefdeadbeef0000"))
                .get()
                .satisfies(definition -> {
                    assertThat(definition.title()).isEqualTo("Test");
                    assertThat(definition.description()).isEqualTo("A test event definition");
                    assertThat(definition.config()).isInstanceOf(EventProcessorExecutionJob.Config.class);

                    final EventProcessorExecutionJob.Config config = (EventProcessorExecutionJob.Config) definition.config();


                    assertThat(config.processingWindowSize()).isEqualTo(300000);
                    assertThat(config.processingHopSize()).isEqualTo(60000);

                    assertThat(jobTriggerService.nextRunnableTrigger()).get().satisfies(trigger -> {
                        assertThat(trigger.jobDefinitionId()).isEqualTo(definition.id());
                        assertThat(trigger.schedule()).isInstanceOf(IntervalJobSchedule.class);

                        final IntervalJobSchedule schedule = (IntervalJobSchedule) trigger.schedule();

                        assertThat(schedule.interval()).isEqualTo(60000);
                        assertThat(schedule.unit()).isEqualTo(TimeUnit.MILLISECONDS);
                    });
                });


        assertThat(jobDefinitionService.get("54e3deadbeefdeadbeef0001")).isNotPresent();
        assertThat(jobTriggerService.get("54e3deadbeefdeadbeef0002")).isNotPresent();
    }

    @Test
    @MongoDBFixtures("event-processors-without-schedule.json")
    public void scheduleWithMissingEventDefinition() {
        final String id = "54e3deadbeefdeadbeef9999";

        // The event definition should not exist so our test works
        assertThat(eventDefinitionService.get(id)).isNotPresent();

        assertThatThrownBy(() -> handler.schedule(id))
                .hasMessageContaining("doesn't exist")
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @MongoDBFixtures("event-processors.json")
    public void unschedule() {
        assertThat(eventDefinitionService.get("54e3deadbeefdeadbeef0000")).isPresent();
        assertThat(jobDefinitionService.get("54e3deadbeefdeadbeef0001")).isPresent();
        assertThat(jobTriggerService.get("54e3deadbeefdeadbeef0002")).isPresent();

        handler.unschedule("54e3deadbeefdeadbeef0000");

        // Unschedule should NOT delete the event definition!
        assertThat(eventDefinitionService.get("54e3deadbeefdeadbeef0000")).isPresent();

        // Only the job definition and the trigger
        assertThat(jobDefinitionService.get("54e3deadbeefdeadbeef0001")).isNotPresent();
        assertThat(jobTriggerService.get("54e3deadbeefdeadbeef0002")).isNotPresent();
    }

    @Test
    @MongoDBFixtures("event-processors.json")
    public void unscheduleWithMissingEventDefinition() {
        final String id = "54e3deadbeefdeadbeef9999";

        // The event definition should not exist so our test works
        assertThat(eventDefinitionService.get(id)).isNotPresent();

        assertThatThrownBy(() -> handler.unschedule(id))
                .hasMessageContaining("doesn't exist")
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @MongoDBFixtures("event-processors.json")
    public void unscheduleRemovesNotifications() {
        assertThat(jobTriggerService.get("61fbcca5b2507945cc120001")).isPresent();
        assertThat(jobTriggerService.get("61fbcca5b2507945cc120002")).isPresent();

        handler.unschedule("54e3deadbeefdeadbeef0000");

        assertThat(jobTriggerService.get("61fbcca5b2507945cc120001")).isNotPresent();
        assertThat(jobTriggerService.get("61fbcca5b2507945cc120002")).isPresent();
    }

    @Test
    public void createUsesJobTypeFromSchedulerConfig() {
        final EventDefinitionDto dto = handler.create(longRunningDefinition(), Optional.empty());

        final JobDefinitionDto jobDefinition = jobDefinitionService.getByConfigField("event_definition_id", dto.id())
                .orElseThrow(AssertionError::new);
        assertThat(jobDefinition.config()).isInstanceOf(TestLongRunningJobConfig.class);
        assertThat(jobTriggerService.getOneForJob(jobDefinition.id())).get()
                .satisfies(trigger -> assertThat(trigger.jobDefinitionType()).isEqualTo(TestLongRunningJobConfig.TYPE_NAME));
    }

    @Test
    @MongoDBFixtures("event-processors.json")
    public void updateToAnotherJobTypeReplacesTrigger() {
        final EventDefinitionDto existingDto = eventDefinitionService.get("54e3deadbeefdeadbeef0000").orElseThrow(AssertionError::new);
        assertThat(jobTriggerService.get("54e3deadbeefdeadbeef0002")).get()
                .satisfies(trigger -> assertThat(trigger.data()).isPresent());

        handler.update(existingDto.toBuilder().config(new TestLongRunningProcessorConfig(
                TestLongRunningProcessorConfig.TYPE_NAME, 300000, 60000)).build(), true);

        assertThat(jobDefinitionService.get("54e3deadbeefdeadbeef0001")).get()
                .satisfies(definition -> assertThat(definition.config()).isInstanceOf(TestLongRunningJobConfig.class));
        assertThat(jobTriggerService.get("54e3deadbeefdeadbeef0002")).isEmpty();
        assertThat(jobTriggerService.getOneForJob("54e3deadbeefdeadbeef0001")).get().satisfies(trigger -> {
            assertThat(trigger.jobDefinitionType()).isEqualTo(TestLongRunningJobConfig.TYPE_NAME);
            assertThat(trigger.data()).isEmpty();
        });
    }

    private EventDefinitionDto longRunningDefinition() {
        return EventDefinitionDto.builder()
                .title("Long running")
                .description("Runs on its own job type")
                .config(new TestLongRunningProcessorConfig(TestLongRunningProcessorConfig.TYPE_NAME, 300000, 60000))
                .priority(3)
                .alert(false)
                .notificationSettings(EventNotificationSettings.withGracePeriod(60000))
                .keySpec(ImmutableList.of())
                .notifications(ImmutableList.of())
                .build();
    }

    /**
     * Event processor config that runs on {@link TestLongRunningJobConfig} and requires a scheduler capability.
     */
    @JsonAutoDetect(getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
    record TestLongRunningProcessorConfig(@JsonProperty("type") String type,
                                          @JsonProperty("search_within_ms") long searchWithinMs,
                                          @JsonProperty("execute_every_ms") long executeEveryMs) implements EventProcessorConfig {
        static final String TYPE_NAME = "__test_long_running_processor__";

        @Override
        public Optional<EventProcessorSchedulerConfig> toJobSchedulerConfig(EventDefinition eventDefinition, JobSchedulerClock clock) {
            final DateTime now = clock.nowUTC();
            final TestLongRunningJobConfig jobConfig = new TestLongRunningJobConfig(TestLongRunningJobConfig.TYPE_NAME,
                    eventDefinition.id(),
                    TestEventProcessorParameters.builder().timerange(AbsoluteRange.create(now.minus(searchWithinMs), now)).build(),
                    searchWithinMs, executeEveryMs, false, false);
            final IntervalJobSchedule schedule = IntervalJobSchedule.builder()
                    .interval(executeEveryMs)
                    .unit(TimeUnit.MILLISECONDS)
                    .build();
            return Optional.of(EventProcessorSchedulerConfig.builder()
                    .jobDefinitionConfig(jobConfig)
                    .schedule(schedule)
                    .build());
        }

        @Override
        public ValidationResult validate(UserContext userContext) {
            return new ValidationResult();
        }

        @Override
        public EventProcessorConfigEntity toContentPackEntity(EntityDescriptorIds entityDescriptorIds) {
            return null;
        }
    }

    @JsonAutoDetect(getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
    record TestLongRunningJobConfig(@JsonProperty("type") String type,
                                    @JsonProperty("event_definition_id") String eventDefinitionId,
                                    @JsonProperty("parameters") EventProcessorParametersWithTimerange parameters,
                                    @JsonProperty("processing_window_size") long processingWindowSize,
                                    @JsonProperty("processing_hop_size") long processingHopSize,
                                    @JsonProperty("is_cron") boolean isCron,
                                    @JsonProperty("disable_catchup") boolean disableCatchup) implements EventProcessorJobConfig {
        static final String TYPE_NAME = "__test_long_running_job__";
    }

    @ExtendWith(MongoDBExtension.class)
    static class TestEntityScope extends EntityScope {
        public static final String NAME = "TESTSCOPE";

        @Override
        public String getName() {
            return NAME;
        }

        @Override
        public boolean isMutable() {
            return false;
        }

        @Override
        public boolean isDeletable() {
            return false;
        }
    }
}
