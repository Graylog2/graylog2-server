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
package org.graylog2.contentpacks;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.NamedType;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import org.bson.types.ObjectId;
import org.graylog.events.TestEventProcessorConfig;
import org.graylog.events.conditions.Expr;
import org.graylog.events.contentpack.entities.AggregationEventProcessorConfigEntity;
import org.graylog.events.contentpack.entities.EventDefinitionEntity;
import org.graylog.events.contentpack.entities.SeriesSpecEntity;
import org.graylog.events.contentpack.facade.EventDefinitionFacade;
import org.graylog.events.fields.EventFieldSpec;
import org.graylog.events.fields.FieldValueType;
import org.graylog.events.notifications.EventNotificationSettings;
import org.graylog.events.processor.DBEventDefinitionService;
import org.graylog.events.processor.EventDefinitionDto;
import org.graylog.events.processor.EventDefinitionEnableChecks;
import org.graylog.events.processor.EventDefinitionHandler;
import org.graylog.events.processor.EventDefinitionNormalizers;
import org.graylog.events.processor.aggregation.AggregationConditions;
import org.graylog.grn.GRN;
import org.graylog.grn.GRNRegistry;
import org.graylog.grn.GRNTypes;
import org.graylog.grn.providers.BultinGRNTypeProvider;
import org.graylog.plugins.views.search.Search;
import org.graylog.plugins.views.search.db.SearchDbService;
import org.graylog.plugins.views.search.elasticsearch.ElasticsearchQueryString;
import org.graylog.plugins.views.search.rest.ViewsRestPermissions;
import org.graylog.plugins.views.search.searchtypes.pivot.SeriesSpec;
import org.graylog.plugins.views.search.searchtypes.pivot.series.Count;
import org.graylog.plugins.views.search.views.DisplayModeSettings;
import org.graylog.plugins.views.search.views.FormattingSettings;
import org.graylog.plugins.views.search.views.Titles;
import org.graylog.plugins.views.search.views.ViewDTO;
import org.graylog.plugins.views.search.views.ViewService;
import org.graylog.plugins.views.search.views.ViewSummaryService;
import org.graylog.plugins.views.search.views.widgets.messagelist.MessageListConfigDTO;
import org.graylog.scheduler.DBJobDefinitionService;
import org.graylog.security.Capability;
import org.graylog.security.UserContext;
import org.graylog.security.shares.EntityShareRequest;
import org.graylog.security.shares.EntitySharesService;
import org.graylog2.Configuration;
import org.graylog2.contentpacks.constraints.ConstraintChecker;
import org.graylog2.contentpacks.constraints.GraylogVersionConstraintChecker;
import org.graylog2.contentpacks.exceptions.ContentPackException;
import org.graylog2.contentpacks.exceptions.SkippableEntityException;
import org.graylog2.contentpacks.facades.EntityWithExcerptFacade;
import org.graylog2.contentpacks.facades.GrokPatternFacade;
import org.graylog2.contentpacks.facades.InputFacade;
import org.graylog2.contentpacks.facades.OutputFacade;
import org.graylog2.contentpacks.facades.SearchFacade;
import org.graylog2.contentpacks.facades.StreamFacade;
import org.graylog2.contentpacks.facades.StreamReferenceFacade;
import org.graylog2.contentpacks.model.ContentPackInstallation;
import org.graylog2.contentpacks.model.ContentPackUninstallDetails;
import org.graylog2.contentpacks.model.ContentPackUninstallation;
import org.graylog2.contentpacks.model.ContentPackUpgrade;
import org.graylog2.contentpacks.model.ContentPackV1;
import org.graylog2.contentpacks.model.ModelId;
import org.graylog2.contentpacks.model.ModelType;
import org.graylog2.contentpacks.model.ModelTypes;
import org.graylog2.contentpacks.model.entities.Entity;
import org.graylog2.contentpacks.model.entities.EntityV1;
import org.graylog2.contentpacks.model.entities.InputEntity;
import org.graylog2.contentpacks.model.entities.NativeEntityDescriptor;
import org.graylog2.contentpacks.model.entities.QueryEntity;
import org.graylog2.contentpacks.model.entities.SearchEntity;
import org.graylog2.contentpacks.model.entities.StreamReferenceEntity;
import org.graylog2.contentpacks.model.entities.ViewEntity;
import org.graylog2.contentpacks.model.entities.ViewStateEntity;
import org.graylog2.contentpacks.model.entities.WidgetEntity;
import org.graylog2.contentpacks.model.entities.references.ReferenceMap;
import org.graylog2.contentpacks.model.entities.references.ValueReference;
import org.graylog2.database.NotFoundException;
import org.graylog2.grok.GrokPattern;
import org.graylog2.grok.GrokPatternService;
import org.graylog2.indexer.indexset.IndexSetService;
import org.graylog2.inputs.Input;
import org.graylog2.inputs.InputService;
import org.graylog2.inputs.converters.ConverterFactory;
import org.graylog2.inputs.extractors.ExtractorFactory;
import org.graylog2.inputs.gelf.udp.GELFUDPInput;
import org.graylog2.lookup.db.DBLookupTableService;
import org.graylog2.plugin.PluginMetaData;
import org.graylog2.plugin.ServerStatus;
import org.graylog2.plugin.database.users.User;
import org.graylog2.plugin.indexer.searches.timeranges.KeywordRange;
import org.graylog2.plugin.outputs.MessageOutput;
import org.graylog2.plugin.streams.Output;
import org.graylog2.plugin.streams.Stream;
import org.graylog2.plugin.streams.StreamRule;
import org.graylog2.plugin.streams.StreamRuleType;
import org.graylog2.security.SecurityTestUtils;
import org.graylog2.security.WithAuthorization;
import org.graylog2.security.WithAuthorizationExtension;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.graylog2.shared.inputs.InputRegistry;
import org.graylog2.shared.inputs.MessageInputFactory;
import org.graylog2.shared.security.RestPermissions;
import org.graylog2.shared.users.UserService;
import org.graylog2.streams.FavoriteFieldsService;
import org.graylog2.streams.OutputService;
import org.graylog2.streams.StreamImpl;
import org.graylog2.streams.StreamMock;
import org.graylog2.streams.StreamRuleImpl;
import org.graylog2.streams.StreamRuleService;
import org.graylog2.streams.StreamService;
import org.graylog2.streams.matchers.StreamRuleMock;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.graylog2.plugin.streams.Stream.ALL_SYSTEM_STREAM_IDS;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, WithAuthorizationExtension.class})
public class ContentPackServiceTest {
    private final String TEST_USER = "test_user";

    private final ObjectMapper objectMapper = new ObjectMapperProvider().get();

    @Mock
    private StreamService streamService;
    @Mock
    private StreamRuleService streamRuleService;
    @Mock
    private IndexSetService indexSetService;
    @Mock
    private OutputService outputService;
    @Mock
    private GrokPatternService patternService;
    @Mock
    private UserService userService;
    @Mock
    private SearchDbService searchDbService;
    @Mock
    private ViewService viewService;
    @Mock
    private ViewSummaryService viewSummaryService;
    @Mock
    private EventDefinitionHandler eventDefinitionHandler;
    @Mock
    private DBJobDefinitionService jobDefinitionService;
    @Mock
    private DBEventDefinitionService eventDefinitionService;
    @Mock
    private User mockUser;
    @Mock
    private ContentPackInstallationPersistenceService contentPackInstallService;
    @Mock
    private InputService inputService;
    @Mock
    private InputRegistry inputRegistry;
    @Mock
    private DBLookupTableService lookupTableService;
    @Mock
    private GrokPatternService grokPatternService;
    @Mock
    private MessageInputFactory messageInputFactory;
    @Mock
    private ExtractorFactory extractorFactory;
    @Mock
    private ConverterFactory converterFactory;
    @Mock
    private ServerStatus serverStatus;
    @Mock
    private Configuration configuration;
    @Mock
    private EntitySharesService entitySharesService;
    @Mock
    private FavoriteFieldsService favoriteFieldsService;

    private ContentPackService contentPackService;

    private ContentPackV1 contentPack;
    private ContentPackInstallation contentPackInstallation;
    private GrokPattern grokPattern;
    private ImmutableSet<NativeEntityDescriptor> nativeEntityDescriptors;
    private ImmutableMap<ModelId, Object> entityObjectMap;

    @BeforeEach
    public void setUp() throws Exception {
        final ContentPackInstallationPersistenceService contentPackInstallationPersistenceService =
                contentPackInstallService;
        final Set<ConstraintChecker> constraintCheckers = Collections.singleton(new GraylogVersionConstraintChecker());
        final Set<PluginMetaData> pluginMetaData = new HashSet<>();
        final Map<String, MessageOutput.Factory<? extends MessageOutput>> outputFactories = new HashMap<>();
        final Map<String, MessageOutput.Factory2<? extends MessageOutput>> outputFactories2 = new HashMap<>();
        final Map<ModelType, EntityWithExcerptFacade<?, ?>> entityFacades = ImmutableMap.of(
                ModelTypes.GROK_PATTERN_V1, new GrokPatternFacade(objectMapper, patternService),
                ModelTypes.STREAM_V1, new StreamFacade(objectMapper, streamService, streamRuleService, indexSetService, userService, favoriteFieldsService),
                ModelTypes.STREAM_REF_V1, new StreamReferenceFacade(objectMapper, streamService, streamRuleService, indexSetService, userService, favoriteFieldsService),
                ModelTypes.OUTPUT_V1, new OutputFacade(objectMapper, outputService, pluginMetaData, outputFactories, outputFactories2),
                ModelTypes.SEARCH_V1, new SearchFacade(objectMapper, searchDbService, viewService, viewSummaryService, userService),
                ModelTypes.EVENT_DEFINITION_V1, new EventDefinitionFacade(objectMapper, eventDefinitionHandler, pluginMetaData, jobDefinitionService, eventDefinitionService, userService, EventDefinitionNormalizers.none(), EventDefinitionEnableChecks.none()),
                ModelTypes.INPUT_V1, new InputFacade(objectMapper, inputService, inputRegistry, lookupTableService, grokPatternService, messageInputFactory,
                        extractorFactory, converterFactory, serverStatus, pluginMetaData, new HashMap<>())
        );
        contentPackService = new ContentPackService(contentPackInstallationPersistenceService, constraintCheckers, entityFacades,
                new ObjectMapper(), configuration, userService, streamService, new GRNRegistry(Set.of(new BultinGRNTypeProvider())), entitySharesService);

        Map<String, String> entityData = new HashMap<>(2);
        entityData.put("name", "NAME");
        entityData.put("pattern", "\\w");
        grokPattern = GrokPattern.builder()
                .pattern("\\w")
                .name("NAME")
                .build();

        JsonNode jsonData = objectMapper.convertValue(entityData, JsonNode.class);
        EntityV1 entityV1 = EntityV1.builder()
                .id(ModelId.of("12345"))
                .type(ModelTypes.GROK_PATTERN_V1)
                .data(jsonData)
                .build();
        ImmutableSet<Entity> entities = ImmutableSet.of(entityV1);
        NativeEntityDescriptor nativeEntityDescriptor = NativeEntityDescriptor
                .create(ModelId.of("12345"), "dead-beef1", ModelTypes.GROK_PATTERN_V1, "NAME");
        nativeEntityDescriptors = ImmutableSet.of(nativeEntityDescriptor);
        entityObjectMap = ImmutableMap.of(nativeEntityDescriptor.contentPackEntityId(), grokPattern);
        contentPack = ContentPackV1.builder()
                .description("test")
                .entities(entities)
                .name("test")
                .revision(1)
                .summary("")
                .vendor("")
                .url(URI.create("http://graylog.com"))
                .id(ModelId.of("dead-beef"))
                .build();
        contentPackInstallation = ContentPackInstallation.builder()
                .contentPackId(ModelId.of("dead-beef"))
                .contentPackRevision(1)
                .entities(nativeEntityDescriptors)
                .comment("Installed")
                .parameters(ImmutableMap.copyOf(Collections.emptyMap()))
                .createdAt(Instant.now())
                .createdBy("me")
                .build();
    }

    @Test
    @WithAuthorization(permissions = {ViewsRestPermissions.VIEW_CREATE, RestPermissions.EVENT_DEFINITIONS_CREATE})
    public void installContentPackWithSystemStreamDependencies() throws Exception {
        ImmutableSet<Entity> entities = ImmutableSet.of(createTestViewEntity(), createTestEventDefinitionEntity());
        ContentPackV1 contentPack = ContentPackV1.builder()
                .description("test")
                .entities(entities)
                .name("test")
                .revision(1)
                .summary("")
                .vendor("")
                .url(URI.create("http://graylog.com"))
                .id(ModelId.of("dead-beef"))
                .build();

        when(streamService.getSystemStreamIds(true)).thenReturn(ALL_SYSTEM_STREAM_IDS);
        for (String id : ALL_SYSTEM_STREAM_IDS) {
            when(streamService.load(id)).thenReturn(createTestStream(id));
            when(streamService.isSystemStream(id)).thenReturn(true);
        }
        when(mockUser.getId()).thenReturn(TEST_USER);
        when(mockUser.getName()).thenReturn(TEST_USER);
        when(userService.load(TEST_USER)).thenReturn(mockUser);
        when(userService.loadById(TEST_USER)).thenReturn(mockUser);
        when(searchDbService.save(any())).thenReturn(Search.builder().id("id").build());
        when(viewService.saveWithOwner(any(), any())).thenReturn(ViewDTO.builder().id("id").title("title").searchId("id").state(Collections.emptyMap()).build());
        when(eventDefinitionHandler.create(any(), any())).thenReturn(createTestEventDefinitionDto());

        contentPackService.installContentPack(contentPack, Collections.emptyMap(), "", TEST_USER, EntityShareRequest.EMPTY);

        verify(entitySharesService, never()).updateEntityShares(any(GRN.class), any(EntityShareRequest.class), any(User.class));
    }

    @Test
    @WithAuthorization(permissions = {ViewsRestPermissions.VIEW_CREATE, RestPermissions.EVENT_DEFINITIONS_CREATE})
    public void installContentPackWithSharingConfiguration() throws Exception {
        ImmutableSet<Entity> entities = ImmutableSet.of(createTestViewEntity(), createTestEventDefinitionEntity());
        ContentPackV1 contentPack = ContentPackV1.builder()
                .description("test")
                .entities(entities)
                .name("test")
                .revision(1)
                .summary("")
                .vendor("")
                .url(URI.create("http://graylog.com"))
                .id(ModelId.of("dead-beef"))
                .build();

        when(streamService.getSystemStreamIds(true)).thenReturn(ALL_SYSTEM_STREAM_IDS);
        for (String id : ALL_SYSTEM_STREAM_IDS) {
            when(streamService.load(id)).thenReturn(createTestStream(id));
            when(streamService.isSystemStream(id)).thenReturn(true);
        }
        when(mockUser.getId()).thenReturn(TEST_USER);
        when(mockUser.getName()).thenReturn(TEST_USER);
        when(userService.load(TEST_USER)).thenReturn(mockUser);
        when(userService.loadById(TEST_USER)).thenReturn(mockUser);
        when(searchDbService.save(any())).thenReturn(Search.builder().id("id").build());
        when(viewService.saveWithOwner(any(), any())).thenReturn(ViewDTO.builder().id("id").title("title").searchId("id").state(Collections.emptyMap()).build());
        when(eventDefinitionHandler.create(any(), any())).thenReturn(createTestEventDefinitionDto());

        final var entityShareRequest = EntityShareRequest.create(Map.of(GRN.builder().type("user").grnType(GRNTypes.USER).entity("deadbeef").build(), Capability.VIEW));
        contentPackService.installContentPack(contentPack, Collections.emptyMap(), "", TEST_USER, entityShareRequest);

        verify(entitySharesService, times(entities.size())).updateEntityShares(any(GRN.class), eq(entityShareRequest), any(User.class));
    }

    @Test
    @WithAuthorization(permissions = {"inputs:create", "input_types:create:org.graylog2.inputs.gelf.udp.GELFUDPInput"})
    public void installContentPackWithCloudCheck() throws Exception {
        ImmutableSet<Entity> entities = ImmutableSet.of(createTestGelfUDPEntity());
        ContentPackV1 contentPack = ContentPackV1.builder()
                .description("test")
                .entities(entities)
                .name("test")
                .revision(1)
                .summary("")
                .vendor("")
                .url(URI.create("http://graylog.com"))
                .id(ModelId.of("dead-beef"))
                .build();

        Input input = mock(Input.class);
        GELFUDPInput gelfUDPInput = mock(GELFUDPInput.class);
        when(messageInputFactory.create(any(), any())).thenReturn(gelfUDPInput);
        when(inputService.find(any())).thenReturn(input);
        when(input.getId()).thenReturn("id1");
        when(input.getTitle()).thenReturn("myGelfUDP");

        ArgumentCaptor<ContentPackInstallation> captor = ArgumentCaptor.forClass(ContentPackInstallation.class);
        when(contentPackInstallService.insert(captor.capture())).thenReturn(null);

        when(configuration.isCloud()).thenReturn(false);
        when(mockUser.getId()).thenReturn(TEST_USER);
        when(mockUser.getName()).thenReturn(TEST_USER);
        when(userService.load(TEST_USER)).thenReturn(mockUser);
        when(userService.loadById(TEST_USER)).thenReturn(mockUser);
        contentPackService.installContentPack(contentPack, Collections.emptyMap(), "", TEST_USER, EntityShareRequest.EMPTY);
        assertThat(captor.getValue().entities()).hasSize(1);

        when(configuration.isCloud()).thenReturn(true);
        contentPackService.installContentPack(contentPack, Collections.emptyMap(), "", TEST_USER, EntityShareRequest.EMPTY);
        assertThat(captor.getValue().entities()).isEmpty();
    }

    @Test
    @WithAuthorization(permissions = {RestPermissions.STREAMS_CREATE})
    public void installContentPackSkipsUnresolvableStreamReference() throws Exception {
        // A stream_title reference to a stream that does not exist on the target system must be skipped (with a
        // warning) rather than aborting the whole content pack installation.
        final EntityV1 streamReference = EntityV1.builder()
                .id(ModelId.of("stream-ref-cp-id"))
                .type(ModelTypes.STREAM_REF_V1)
                .data(objectMapper.convertValue(StreamReferenceEntity.create(ValueReference.of("Missing Stream")), JsonNode.class))
                .build();
        final ContentPackV1 contentPack = ContentPackV1.builder()
                .description("test")
                .entities(ImmutableSet.of(streamReference))
                .name("test")
                .revision(1)
                .summary("")
                .vendor("")
                .url(URI.create("http://graylog.com"))
                .id(ModelId.of("dead-beef"))
                .build();

        when(streamService.loadAllByTitle("Missing Stream")).thenReturn(Collections.emptyList());
        when(mockUser.getId()).thenReturn(TEST_USER);
        when(mockUser.getName()).thenReturn(TEST_USER);
        when(userService.load(TEST_USER)).thenReturn(mockUser);
        when(userService.loadById(TEST_USER)).thenReturn(mockUser);

        final ArgumentCaptor<ContentPackInstallation> captor = ArgumentCaptor.forClass(ContentPackInstallation.class);
        when(contentPackInstallService.insert(captor.capture())).thenReturn(null);

        contentPackService.installContentPack(contentPack, Collections.emptyMap(), "", TEST_USER, EntityShareRequest.EMPTY);

        assertThat(captor.getValue().entities()).isEmpty();
    }

    @Test
    @WithAuthorization(permissions = {"inputs:create"})
    public void installContentPackWithMissingPermissionFails() throws Exception {
        ImmutableSet<Entity> entities = ImmutableSet.of(createTestGelfUDPEntity());
        ContentPackV1 contentPack = ContentPackV1.builder()
                .description("test")
                .entities(entities)
                .name("test")
                .revision(1)
                .summary("")
                .vendor("")
                .url(URI.create("http://graylog.com"))
                .id(ModelId.of("dead-beef"))
                .build();

        UserContext userContext = SecurityTestUtils.getUserContext(userService);
        assertThatThrownBy(() -> contentPackService.installContentPack(contentPack, Collections.emptyMap(), "", userContext, EntityShareRequest.EMPTY))
                .isInstanceOf(ContentPackException.class);
    }

    @Test
    public void uninstallContentPack() throws NotFoundException {
        /* Test successful uninstall */
        when(patternService.load("dead-beef1")).thenReturn(grokPattern);
        ContentPackUninstallation expectSuccess = ContentPackUninstallation.builder()
                .skippedEntities(ImmutableSet.of())
                .failedEntities(ImmutableSet.of())
                .entities(nativeEntityDescriptors)
                .entityObjects(entityObjectMap)
                .build();

        ContentPackUninstallation resultSuccess = contentPackService.uninstallContentPack(contentPack, contentPackInstallation);
        assertThat(resultSuccess).isEqualTo(expectSuccess);

        /* Test skipped uninstall */
        when(contentPackInstallService.countInstallationOfEntityById(ModelId.of("dead-beef1"))).thenReturn((long) 2);
        ContentPackUninstallation expectSkip = ContentPackUninstallation.builder()
                .skippedEntities(nativeEntityDescriptors)
                .failedEntities(ImmutableSet.of())
                .entities(ImmutableSet.of())
                .entityObjects(ImmutableMap.of())
                .build();
        ContentPackUninstallation resultSkip = contentPackService.uninstallContentPack(contentPack, contentPackInstallation);
        assertThat(resultSkip).isEqualTo(expectSkip);

        /* Test skipped uninstall */
        when(contentPackInstallService.countInstallationOfEntityById(ModelId.of("dead-beef1"))).thenReturn((long) 1);
        when(contentPackInstallService.countInstallationOfEntityByIdAndFoundOnSystem(ModelId.of("dead-beef1"))).thenReturn((long) 1);
        ContentPackUninstallation expectSkip2 = ContentPackUninstallation.builder()
                .skippedEntities(nativeEntityDescriptors)
                .failedEntities(ImmutableSet.of())
                .entities(ImmutableSet.of())
                .entityObjects(ImmutableMap.of())
                .build();
        ContentPackUninstallation resultSkip2 = contentPackService.uninstallContentPack(contentPack, contentPackInstallation);
        assertThat(resultSkip2).isEqualTo(expectSkip2);

        /* Test not found while uninstall */
        when(contentPackInstallService.countInstallationOfEntityById(ModelId.of("dead-beef1"))).thenReturn((long) 1);
        when(contentPackInstallService.countInstallationOfEntityByIdAndFoundOnSystem(ModelId.of("dead-beef1"))).thenReturn((long) 0);
        when(patternService.load("dead-beef1")).thenThrow(new NotFoundException("Not found."));
        ContentPackUninstallation expectFailure = ContentPackUninstallation.builder()
                .skippedEntities(ImmutableSet.of())
                .failedEntities(ImmutableSet.of())
                .entities(ImmutableSet.of())
                .entityObjects(ImmutableMap.of())
                .build();

        ContentPackUninstallation resultFailure = contentPackService.uninstallContentPack(contentPack, contentPackInstallation);
        assertThat(resultFailure).isEqualTo(expectFailure);
    }

    @Test
    @WithAuthorization(permissions = {"inputs:create"})
    public void upgradeContentPackRecreatesNonUpdatableEntityType() throws Exception {
        // GrokPatternFacade does not implement UpdatableEntityFacade, so an existing grok pattern
        // falls back to delete-and-recreate on upgrade: content stays fresh, but the ID changes.
        GrokPattern existingPattern = GrokPattern.builder().id("dead-beef1").name("NAME").pattern("\\w").build();
        when(patternService.load("dead-beef1")).thenReturn(existingPattern);
        GrokPattern recreatedPattern = GrokPattern.builder().id("recreated-id").name("NAME").pattern("\\w").build();
        when(patternService.save(any())).thenReturn(recreatedPattern);
        when(mockUser.getName()).thenReturn(TEST_USER);
        when(userService.loadById(any())).thenReturn(mockUser);
        when(contentPackInstallService.insert(any())).thenAnswer(i -> i.getArgument(0));

        UserContext userContext = SecurityTestUtils.getUserContext(userService);
        ContentPackUpgrade result = contentPackService.upgradeContentPack(
                contentPack, contentPackInstallation, Collections.emptyMap(), "Upgrade", userContext, EntityShareRequest.EMPTY);

        verify(patternService).delete("dead-beef1");

        assertThat(result.installation().entities()).hasSize(1);
        NativeEntityDescriptor descriptor = result.installation().entities().iterator().next();
        assertThat(descriptor.id()).isEqualTo(ModelId.of("recreated-id"));
        assertThat(descriptor.contentPackEntityId()).isEqualTo(ModelId.of("12345"));

        // The old entity is still snapshotted for the preservation service.
        assertThat(result.oldEntitySnapshots().entityObjects()).containsKey(ModelId.of("12345"));
        assertThat(result.oldEntitySnapshots().entityObjects().get(ModelId.of("12345"))).isEqualTo(existingPattern);
    }

    @Test
    @WithAuthorization(permissions = {ViewsRestPermissions.VIEW_CREATE, RestPermissions.EVENT_DEFINITIONS_CREATE})
    public void upgradeContentPackWithMultipleEntityTypes() throws Exception {
        ImmutableSet<Entity> entities = ImmutableSet.of(createTestViewEntity(), createTestEventDefinitionEntity());
        ContentPackV1 newPack = ContentPackV1.builder()
                .description("test")
                .entities(entities)
                .name("test")
                .revision(2)
                .summary("")
                .vendor("")
                .url(URI.create("http://graylog.com"))
                .id(ModelId.of("dead-beef"))
                .build();

        NativeEntityDescriptor viewDescriptor = NativeEntityDescriptor.create(
                ModelId.of("1"), "view-native-id", ModelTypes.SEARCH_V1, "title", false);
        NativeEntityDescriptor eventDefDescriptor = NativeEntityDescriptor.create(
                ModelId.of("beef-1337"), "eventdef-native-id", ModelTypes.EVENT_DEFINITION_V1, "title", false);

        ContentPackInstallation oldInstall = ContentPackInstallation.builder()
                .contentPackId(ModelId.of("dead-beef"))
                .contentPackRevision(1)
                .entities(ImmutableSet.of(viewDescriptor, eventDefDescriptor))
                .comment("Installed")
                .parameters(ImmutableMap.copyOf(Collections.emptyMap()))
                .createdAt(Instant.now())
                .createdBy("me")
                .build();

        when(streamService.getSystemStreamIds(true)).thenReturn(ALL_SYSTEM_STREAM_IDS);
        for (String id : ALL_SYSTEM_STREAM_IDS) {
            when(streamService.load(id)).thenReturn(createTestStream(id));
            when(streamService.isSystemStream(id)).thenReturn(true);
        }

        ViewDTO existingView = ViewDTO.builder().id("view-native-id").title("title").searchId("search-id").state(Collections.emptyMap()).build();
        when(viewService.get("view-native-id")).thenReturn(Optional.of(existingView));

        EventDefinitionDto existingEventDef = createTestEventDefinitionDto().toBuilder().id("eventdef-native-id").build();
        when(eventDefinitionService.get("eventdef-native-id")).thenReturn(Optional.of(existingEventDef));

        when(mockUser.getName()).thenReturn(TEST_USER);
        when(userService.loadById(any())).thenReturn(mockUser);
        when(contentPackInstallService.insert(any())).thenAnswer(i -> i.getArgument(0));

        UserContext userContext = SecurityTestUtils.getUserContext(userService);
        ContentPackUpgrade result = contentPackService.upgradeContentPack(
                newPack, oldInstall, Collections.emptyMap(), "Upgrade", userContext, EntityShareRequest.EMPTY);

        assertThat(result.installation().entities()).hasSize(2);
        Set<ModelId> preservedIds = result.installation().entities().stream()
                .map(NativeEntityDescriptor::id)
                .collect(Collectors.toSet());
        assertThat(preservedIds).containsExactlyInAnyOrder(
                ModelId.of("view-native-id"), ModelId.of("eventdef-native-id"));

        assertThat(result.oldEntitySnapshots().entityObjects()).hasSize(2);
    }

    @Test
    @WithAuthorization(permissions = {"inputs:create"})
    public void upgradeContentPackCreatesNewEntityWhenNotInOldInstallation() throws Exception {
        GrokPattern savedPattern = GrokPattern.builder().id("new-id").name("NAME").pattern("\\w").build();
        when(patternService.save(any())).thenReturn(savedPattern);
        when(mockUser.getName()).thenReturn(TEST_USER);
        when(userService.loadById(any())).thenReturn(mockUser);
        when(contentPackInstallService.insert(any())).thenAnswer(i -> i.getArgument(0));

        ContentPackInstallation emptyOldInstall = ContentPackInstallation.builder()
                .contentPackId(ModelId.of("dead-beef"))
                .contentPackRevision(0)
                .entities(ImmutableSet.of())
                .comment("Installed")
                .parameters(ImmutableMap.copyOf(Collections.emptyMap()))
                .createdAt(Instant.now())
                .createdBy("me")
                .build();

        UserContext userContext = SecurityTestUtils.getUserContext(userService);
        ContentPackUpgrade result = contentPackService.upgradeContentPack(
                contentPack, emptyOldInstall, Collections.emptyMap(), "Upgrade", userContext, EntityShareRequest.EMPTY);

        assertThat(result.installation().entities()).hasSize(1);
        assertThat(result.oldEntitySnapshots().entityObjects()).isEmpty();
        assertThat(result.oldEntitySnapshots().entities()).isEmpty();
    }

    @Test
    @WithAuthorization(permissions = {"inputs:create"})
    public void upgradeContentPackFallsBackToCreateWhenOldEntityMissing() throws Exception {
        when(patternService.load("dead-beef1")).thenThrow(new NotFoundException("Not found."));

        GrokPattern newGrokPattern = GrokPattern.builder()
                .id("new-id")
                .pattern("\\w")
                .name("NAME")
                .build();
        when(patternService.save(any())).thenReturn(newGrokPattern);
        when(mockUser.getName()).thenReturn(TEST_USER);
        when(userService.loadById(any())).thenReturn(mockUser);
        when(contentPackInstallService.insert(any())).thenAnswer(i -> i.getArgument(0));

        UserContext userContext = SecurityTestUtils.getUserContext(userService);
        ContentPackUpgrade result = contentPackService.upgradeContentPack(
                contentPack, contentPackInstallation, Collections.emptyMap(), "Upgrade", userContext, EntityShareRequest.EMPTY);

        assertThat(result.installation().entities()).hasSize(1);
        NativeEntityDescriptor descriptor = result.installation().entities().iterator().next();
        assertThat(descriptor.id()).isEqualTo(ModelId.of("new-id"));

        assertThat(result.oldEntitySnapshots().entityObjects()).isEmpty();
        assertThat(result.oldEntitySnapshots().entities()).hasSize(1);
        assertThat(result.oldEntitySnapshots().entities().iterator().next().id()).isEqualTo(ModelId.of("dead-beef1"));
    }

    @Test
    @WithAuthorization(permissions = {ViewsRestPermissions.VIEW_CREATE, "inputs:create"})
    public void upgradeContentPackMixedExistingAndNewEntities() throws Exception {
        // Existing entity: a view (updatable facade, update branch). New entity: a grok pattern
        // (create branch, which does not require update support).
        Map<String, String> entityData = new HashMap<>();
        entityData.put("name", "NEW_PATTERN");
        entityData.put("pattern", "\\d+");
        EntityV1 newEntityV1 = EntityV1.builder()
                .id(ModelId.of("entity-2"))
                .type(ModelTypes.GROK_PATTERN_V1)
                .data(objectMapper.convertValue(entityData, JsonNode.class))
                .build();

        ContentPackV1 newPack = ContentPackV1.builder()
                .description("test")
                .entities(ImmutableSet.of(createTestViewEntity(), newEntityV1))
                .name("test")
                .revision(2)
                .summary("")
                .vendor("")
                .url(URI.create("http://graylog.com"))
                .id(ModelId.of("dead-beef"))
                .build();

        NativeEntityDescriptor oldDescriptor = NativeEntityDescriptor.create(
                ModelId.of("1"), "view-native-id", ModelTypes.SEARCH_V1, "title", false);
        ContentPackInstallation oldInstall = ContentPackInstallation.builder()
                .contentPackId(ModelId.of("dead-beef"))
                .contentPackRevision(1)
                .entities(ImmutableSet.of(oldDescriptor))
                .comment("Installed")
                .parameters(ImmutableMap.copyOf(Collections.emptyMap()))
                .createdAt(Instant.now())
                .createdBy("me")
                .build();

        when(streamService.getSystemStreamIds(true)).thenReturn(ALL_SYSTEM_STREAM_IDS);
        for (String id : ALL_SYSTEM_STREAM_IDS) {
            when(streamService.load(id)).thenReturn(createTestStream(id));
            when(streamService.isSystemStream(id)).thenReturn(true);
        }

        ViewDTO existingView = ViewDTO.builder().id("view-native-id").title("title").searchId("search-id").state(Collections.emptyMap()).build();
        when(viewService.get("view-native-id")).thenReturn(Optional.of(existingView));

        GrokPattern newPattern = GrokPattern.builder().id("native-2").name("NEW_PATTERN").pattern("\\d+").build();
        when(patternService.save(any())).thenReturn(newPattern);
        when(mockUser.getName()).thenReturn(TEST_USER);
        when(userService.loadById(any())).thenReturn(mockUser);
        when(contentPackInstallService.insert(any())).thenAnswer(i -> i.getArgument(0));

        UserContext userContext = SecurityTestUtils.getUserContext(userService);
        ContentPackUpgrade result = contentPackService.upgradeContentPack(
                newPack, oldInstall, Collections.emptyMap(), "Upgrade", userContext, EntityShareRequest.EMPTY);

        assertThat(result.installation().entities()).hasSize(2);
        Set<ModelId> nativeIds = result.installation().entities().stream()
                .map(NativeEntityDescriptor::id)
                .collect(Collectors.toSet());
        assertThat(nativeIds).containsExactlyInAnyOrder(ModelId.of("view-native-id"), ModelId.of("native-2"));

        assertThat(result.oldEntitySnapshots().entityObjects()).hasSize(1);
        assertThat(result.oldEntitySnapshots().entityObjects()).containsKey(ModelId.of("1"));
    }

    @Test
    @WithAuthorization(permissions = {"inputs:create"})
    public void upgradeContentPackRollsBackNewlyCreatedEntitiesOnFailure() throws Exception {
        when(patternService.save(any())).thenThrow(new RuntimeException("DB failure"));
        when(mockUser.getName()).thenReturn(TEST_USER);
        when(userService.loadById(any())).thenReturn(mockUser);

        ContentPackInstallation emptyOldInstall = ContentPackInstallation.builder()
                .contentPackId(ModelId.of("dead-beef"))
                .contentPackRevision(0)
                .entities(ImmutableSet.of())
                .comment("Installed")
                .parameters(ImmutableMap.copyOf(Collections.emptyMap()))
                .createdAt(Instant.now())
                .createdBy("me")
                .build();

        UserContext userContext = SecurityTestUtils.getUserContext(userService);
        assertThatThrownBy(() -> contentPackService.upgradeContentPack(
                contentPack, emptyOldInstall, Collections.emptyMap(), "Upgrade", userContext, EntityShareRequest.EMPTY))
                .isInstanceOf(ContentPackException.class)
                .hasMessageContaining("upgrade");

        verify(patternService, never()).delete(any());
    }

    @Test
    @WithAuthorization(permissions = {"inputs:create"})
    public void upgradeContentPackAbortsWhenNonUpdatableEntityCannotBeRecreatedAfterDelete() throws Exception {
        // A non-updatable facade upgrades via delete-and-recreate. If createNativeEntity then throws
        // SkippableEntityException, the old entity has already been deleted, so silently skipping it would lose the
        // entity while still reporting success. The upgrade must abort (and roll back) instead of swallowing it.
        GrokPattern existingPattern = GrokPattern.builder().id("dead-beef1").name("NAME").pattern("\\w").build();
        when(patternService.load("dead-beef1")).thenReturn(existingPattern);
        when(patternService.save(any())).thenThrow(new SkippableEntityException("simulated unresolvable reference"));
        when(mockUser.getName()).thenReturn(TEST_USER);
        when(userService.loadById(any())).thenReturn(mockUser);

        UserContext userContext = SecurityTestUtils.getUserContext(userService);
        assertThatThrownBy(() -> contentPackService.upgradeContentPack(
                contentPack, contentPackInstallation, Collections.emptyMap(), "Upgrade", userContext, EntityShareRequest.EMPTY))
                .isInstanceOf(ContentPackException.class)
                .hasMessageContaining("upgrade");

        // The old entity was already deleted as part of the recreate attempt.
        verify(patternService).delete("dead-beef1");
    }

    @Test
    @WithAuthorization(permissions = {ViewsRestPermissions.VIEW_CREATE, RestPermissions.STREAMS_CREATE})
    public void upgradeContentPackResolvesStreamReferenceWhoseEntityIdChanged() throws Exception {
        // The new revision ships the same stream_title reference under a different content pack entity ID, so there
        // is no old descriptor for it. The upgrade must resolve the existing stream by title instead of trying to
        // create it, and the upgraded view must keep pointing at that stream.
        final String streamId = new ObjectId().toHexString();
        final Stream stream = createTestStream(streamId);
        final EntityV1 streamReference = EntityV1.builder()
                .id(ModelId.of("new-stream-ref"))
                .type(ModelTypes.STREAM_REF_V1)
                .data(objectMapper.convertValue(StreamReferenceEntity.create(ValueReference.of(stream.getTitle())), JsonNode.class))
                .build();
        final ContentPackV1 newPack = ContentPackV1.builder()
                .description("test")
                .entities(ImmutableSet.of(createTestViewEntity(Set.of("new-stream-ref")), streamReference))
                .name("test")
                .revision(2)
                .summary("")
                .vendor("")
                .url(URI.create("http://graylog.com"))
                .id(ModelId.of("dead-beef"))
                .build();

        final NativeEntityDescriptor viewDescriptor = NativeEntityDescriptor.create(
                ModelId.of("1"), "view-native-id", ModelTypes.SEARCH_V1, "title", false);
        final NativeEntityDescriptor oldStreamDescriptor = NativeEntityDescriptor.create(
                ModelId.of("old-stream-ref"), streamId, ModelTypes.STREAM_V1, stream.getTitle(), true);
        final ContentPackInstallation oldInstall = ContentPackInstallation.builder()
                .contentPackId(ModelId.of("dead-beef"))
                .contentPackRevision(1)
                .entities(ImmutableSet.of(viewDescriptor, oldStreamDescriptor))
                .comment("Installed")
                .parameters(ImmutableMap.copyOf(Collections.emptyMap()))
                .createdAt(Instant.now())
                .createdBy("me")
                .build();

        when(streamService.loadAllByTitle(stream.getTitle())).thenReturn(List.of(stream));
        // The old installation still records the stream as found on the system.
        when(contentPackInstallService.countInstallationOfEntityById(ModelId.of(streamId))).thenReturn(1L);
        when(contentPackInstallService.countInstallationOfEntityByIdAndFoundOnSystem(ModelId.of(streamId))).thenReturn(1L);
        final ViewDTO existingView = ViewDTO.builder().id("view-native-id").title("title").searchId("search-id").state(Collections.emptyMap()).build();
        when(viewService.get("view-native-id")).thenReturn(Optional.of(existingView));
        when(mockUser.getName()).thenReturn(TEST_USER);
        when(userService.loadById(any())).thenReturn(mockUser);
        when(contentPackInstallService.insert(any())).thenAnswer(i -> i.getArgument(0));

        final UserContext userContext = SecurityTestUtils.getUserContext(userService);
        final ContentPackUpgrade result = contentPackService.upgradeContentPack(
                newPack, oldInstall, Collections.emptyMap(), "Upgrade", userContext, EntityShareRequest.EMPTY);

        assertThat(result.installation().entities()).containsExactlyInAnyOrder(
                viewDescriptor,
                NativeEntityDescriptor.create(ModelId.of("new-stream-ref"), streamId, ModelTypes.STREAM_V1, stream.getTitle(), true));

        final ArgumentCaptor<ViewDTO> viewCaptor = ArgumentCaptor.forClass(ViewDTO.class);
        verify(viewService).forceUpdate(viewCaptor.capture());
        assertThat(viewCaptor.getValue().state().values())
                .flatMap(state -> state.widgets())
                .flatMap(widget -> widget.streams())
                .containsExactly(streamId);
        verify(streamService, never()).destroy(any());
    }

    @Test
    @WithAuthorization(permissions = {ViewsRestPermissions.VIEW_CREATE, RestPermissions.STREAMS_CREATE})
    public void upgradeContentPackResolvesStreamReferenceWhoseStreamWasRecreated() throws Exception {
        // The stream_title reference keeps its content pack entity ID, but the stream it pointed at was deleted and
        // recreated under the same title, so the old native ID no longer loads. The upgrade must resolve the new
        // stream by title instead of skipping the reference.
        final String deletedStreamId = new ObjectId().toHexString();
        final String recreatedStreamId = new ObjectId().toHexString();
        final Stream recreatedStream = createTestStream(recreatedStreamId);
        final EntityV1 streamReference = EntityV1.builder()
                .id(ModelId.of("stream-ref"))
                .type(ModelTypes.STREAM_REF_V1)
                .data(objectMapper.convertValue(StreamReferenceEntity.create(ValueReference.of(recreatedStream.getTitle())), JsonNode.class))
                .build();
        final ContentPackV1 newPack = ContentPackV1.builder()
                .description("test")
                .entities(ImmutableSet.of(createTestViewEntity(Set.of("stream-ref")), streamReference))
                .name("test")
                .revision(2)
                .summary("")
                .vendor("")
                .url(URI.create("http://graylog.com"))
                .id(ModelId.of("dead-beef"))
                .build();

        final NativeEntityDescriptor viewDescriptor = NativeEntityDescriptor.create(
                ModelId.of("1"), "view-native-id", ModelTypes.SEARCH_V1, "title", false);
        final NativeEntityDescriptor oldStreamDescriptor = NativeEntityDescriptor.create(
                ModelId.of("stream-ref"), deletedStreamId, ModelTypes.STREAM_V1, recreatedStream.getTitle(), true);
        final ContentPackInstallation oldInstall = ContentPackInstallation.builder()
                .contentPackId(ModelId.of("dead-beef"))
                .contentPackRevision(1)
                .entities(ImmutableSet.of(viewDescriptor, oldStreamDescriptor))
                .comment("Installed")
                .parameters(ImmutableMap.copyOf(Collections.emptyMap()))
                .createdAt(Instant.now())
                .createdBy("me")
                .build();

        when(streamService.load(deletedStreamId)).thenThrow(new NotFoundException("Stream was deleted"));
        when(streamService.loadAllByTitle(recreatedStream.getTitle())).thenReturn(List.of(recreatedStream));
        final ViewDTO existingView = ViewDTO.builder().id("view-native-id").title("title").searchId("search-id").state(Collections.emptyMap()).build();
        when(viewService.get("view-native-id")).thenReturn(Optional.of(existingView));
        when(mockUser.getName()).thenReturn(TEST_USER);
        when(userService.loadById(any())).thenReturn(mockUser);
        when(contentPackInstallService.insert(any())).thenAnswer(i -> i.getArgument(0));

        final UserContext userContext = SecurityTestUtils.getUserContext(userService);
        final ContentPackUpgrade result = contentPackService.upgradeContentPack(
                newPack, oldInstall, Collections.emptyMap(), "Upgrade", userContext, EntityShareRequest.EMPTY);

        // No installation uses the recreated stream yet, so it is recorded as found on the system.
        assertThat(result.installation().entities()).containsExactlyInAnyOrder(
                viewDescriptor,
                NativeEntityDescriptor.create(ModelId.of("stream-ref"), recreatedStreamId, ModelTypes.STREAM_V1, recreatedStream.getTitle(), true));

        final ArgumentCaptor<ViewDTO> viewCaptor = ArgumentCaptor.forClass(ViewDTO.class);
        verify(viewService).forceUpdate(viewCaptor.capture());
        assertThat(viewCaptor.getValue().state().values())
                .flatMap(state -> state.widgets())
                .flatMap(widget -> widget.streams())
                .containsExactly(recreatedStreamId);
    }

    @Test
    @WithAuthorization(permissions = {"inputs:create"})
    public void upgradeContentPackCreatesUnmatchedNonReferenceEntityWithoutLookingItUp() throws Exception {
        // Only reference entities are resolved by natural key on upgrade. An unmatched entity of any other type is
        // created from the new revision, as before, so an existing entity with stale content isn't re-adopted.
        final GrokPattern createdPattern = GrokPattern.builder().id("new-id").name("NAME").pattern("\\w").build();
        when(patternService.save(any())).thenReturn(createdPattern);
        when(mockUser.getName()).thenReturn(TEST_USER);
        when(userService.loadById(any())).thenReturn(mockUser);
        when(contentPackInstallService.insert(any())).thenAnswer(i -> i.getArgument(0));

        final NativeEntityDescriptor oldDescriptorWithOtherId = NativeEntityDescriptor.create(
                ModelId.of("old-grok-cp-id"), "old-native-id", ModelTypes.GROK_PATTERN_V1, "NAME", false);
        final ContentPackInstallation oldInstall = contentPackInstallation.toBuilder()
                .entities(ImmutableSet.of(oldDescriptorWithOtherId))
                .build();

        final UserContext userContext = SecurityTestUtils.getUserContext(userService);
        final ContentPackUpgrade result = contentPackService.upgradeContentPack(
                contentPack, oldInstall, Collections.emptyMap(), "Upgrade", userContext, EntityShareRequest.EMPTY);

        verify(patternService, never()).loadByName(any());
        verify(patternService).save(any());
        assertThat(result.installation().entities()).hasSize(1);
        final NativeEntityDescriptor descriptor = result.installation().entities().iterator().next();
        assertThat(descriptor.contentPackEntityId()).isEqualTo(ModelId.of("12345"));
        assertThat(descriptor.id()).isEqualTo(ModelId.of("new-id"));
        assertThat(descriptor.foundOnSystem()).isFalse();
    }

    @Test
    @WithAuthorization(permissions = {"inputs:create"})
    public void upgradeContentPackThatDropsStreamReferenceKeepsFoundOnSystemStream() throws Exception {
        final String streamId = new ObjectId().toHexString();
        final NativeEntityDescriptor oldStreamDescriptor = NativeEntityDescriptor.create(
                ModelId.of("old-stream-ref"), streamId, ModelTypes.STREAM_V1, "Stream Title", true);
        final GrokPattern existingPattern = GrokPattern.builder().id("dead-beef1").name("NAME").pattern("\\w").build();
        final NativeEntityDescriptor grokDescriptor = nativeEntityDescriptors.iterator().next();
        final ContentPackInstallation oldInstall = contentPackInstallation.toBuilder()
                .entities(ImmutableSet.of(grokDescriptor, oldStreamDescriptor))
                .build();

        when(patternService.load("dead-beef1")).thenReturn(existingPattern);
        when(patternService.save(any())).thenReturn(existingPattern);
        when(mockUser.getName()).thenReturn(TEST_USER);
        when(userService.loadById(any())).thenReturn(mockUser);
        when(contentPackInstallService.insert(any())).thenAnswer(i -> i.getArgument(0));

        final UserContext userContext = SecurityTestUtils.getUserContext(userService);
        final ContentPackUpgrade result = contentPackService.upgradeContentPack(
                contentPack, oldInstall, Collections.emptyMap(), "Upgrade", userContext, EntityShareRequest.EMPTY);

        // The dropped stream reference is left for the caller to clean up, which must not delete the stream.
        assertThat(result.oldEntitySnapshots().entities()).contains(oldStreamDescriptor);
        assertThat(contentPackService.deleteNativeEntity(oldStreamDescriptor)).isFalse();

        verify(streamService, never()).load(streamId);
        verify(streamService, never()).destroy(any());
    }

    @Test
    public void deleteNativeEntityKeepsEntityUsedByAnotherInstallation() throws Exception {
        final String streamId = new ObjectId().toHexString();
        final NativeEntityDescriptor sharedStreamDescriptor = NativeEntityDescriptor.create(
                ModelId.of("stream-cp-id"), streamId, ModelTypes.STREAM_V1, "Stream Title", false);
        when(contentPackInstallService.countInstallationOfEntityById(ModelId.of(streamId))).thenReturn(1L);

        assertThat(contentPackService.deleteNativeEntity(sharedStreamDescriptor)).isFalse();

        verify(streamService, never()).load(streamId);
        verify(streamService, never()).destroy(any());
    }

    @Test
    public void deleteNativeEntityDeletesEntityNoInstallationUses() throws Exception {
        final GrokPattern existingPattern = GrokPattern.builder().id("dead-beef1").name("NAME").pattern("\\w").build();
        final NativeEntityDescriptor grokDescriptor = nativeEntityDescriptors.iterator().next();
        when(contentPackInstallService.countInstallationOfEntityById(ModelId.of("dead-beef1"))).thenReturn(0L);
        when(patternService.load("dead-beef1")).thenReturn(existingPattern);

        assertThat(contentPackService.deleteNativeEntity(grokDescriptor)).isTrue();

        verify(patternService).delete("dead-beef1");
    }

    @Test
    public void getUninstallDetails() {
        /* Test will be uninstalled */
        when(contentPackInstallService.countInstallationOfEntityById(ModelId.of("dead-beef1"))).thenReturn((long) 1);
        ContentPackUninstallDetails expect = ContentPackUninstallDetails.create(nativeEntityDescriptors);
        ContentPackUninstallDetails result = contentPackService.getUninstallDetails(contentPack, contentPackInstallation);
        assertThat(result).isEqualTo(expect);

        /* Test nothing will be uninstalled */
        when(contentPackInstallService.countInstallationOfEntityById(ModelId.of("dead-beef1"))).thenReturn((long) 2);
        ContentPackUninstallDetails expectNon = ContentPackUninstallDetails.create(ImmutableSet.of());
        ContentPackUninstallDetails resultNon = contentPackService.getUninstallDetails(contentPack, contentPackInstallation);
        assertThat(resultNon).isEqualTo(expectNon);
    }

    private EntityV1 createTestEventDefinitionEntity() {
        final EventFieldSpec fieldSpec = EventFieldSpec.builder()
                .dataType(FieldValueType.STRING)
                .providers(ImmutableList.of())
                .build();
        final Expr.Greater trueExpr = Expr.Greater.create(Expr.NumberValue.create(2), Expr.NumberValue.create(1));
        final SeriesSpec series = Count.builder().id("id-deef").field("field").build();
        final AggregationConditions condition = AggregationConditions.builder()
                .expression(Expr.And.create(trueExpr, trueExpr))
                .build();
        final AggregationEventProcessorConfigEntity aggregationConfig = AggregationEventProcessorConfigEntity.builder()
                .query(ValueReference.of("author: \"Jane Hopper\""))
                .streams(ALL_SYSTEM_STREAM_IDS)
                .groupBy(ImmutableList.of("project"))
                .series(ImmutableList.of(series).stream().map(SeriesSpecEntity::fromNativeEntity).toList())
                .conditions(condition)
                .executeEveryMs(122200000L)
                .searchWithinMs(1231312123L)
                .build();

        final EventDefinitionEntity eventDefinitionEntity = EventDefinitionEntity.builder()
                .title(ValueReference.of("title"))
                .description(ValueReference.of("description"))
                .priority(ValueReference.of(1))
                .config(aggregationConfig)
                .alert(ValueReference.of(true))
                .fieldSpec(ImmutableMap.of("fieldSpec", fieldSpec))
                .keySpec(ImmutableList.of("keyspec"))
                .notificationSettings(EventNotificationSettings.builder()
                        .gracePeriodMs(123123)
                        .backlogSize(123)
                        .build())
                .notifications(ImmutableList.of())
                .storage(ImmutableList.of())
                .build();

        objectMapper.registerSubtypes(new NamedType(AggregationEventProcessorConfigEntity.class, AggregationEventProcessorConfigEntity.TYPE_NAME));
        final JsonNode data = objectMapper.convertValue(eventDefinitionEntity, JsonNode.class);
        return EntityV1.builder()
                .data(data)
                .id(ModelId.of("beef-1337"))
                .type(ModelTypes.EVENT_DEFINITION_V1)
                .constraints(ImmutableSet.of())
                .build();
    }

    private EntityV1 createTestViewEntity() {
        return createTestViewEntity(ALL_SYSTEM_STREAM_IDS);
    }

    private EntityV1 createTestViewEntity(Set<String> widgetStreams) {
        final QueryEntity query = QueryEntity.builder()
                .id("dead-beef")
                .timerange(KeywordRange.create("last 5 minutes", "Etc/UTC"))
                .query(ElasticsearchQueryString.of("author: Mara Jade"))
                .build();
        final SearchEntity searchEntity = SearchEntity.builder()
                .queries(ImmutableSet.of(query))
                .parameters(ImmutableSet.of())
                .requires(ImmutableMap.of())
                .createdAt(DateTime.now(DateTimeZone.UTC))
                .build();
        final WidgetEntity widgetEntity = WidgetEntity.builder()
                .id("widget-id")
                .type(MessageListConfigDTO.NAME)
                .filters(Collections.emptyList())
                .timerange(KeywordRange.create("last 5 minutes", "Etc/UTC"))
                .query(ElasticsearchQueryString.of("author: Talon Karrde"))
                .streams(widgetStreams)
                .config(MessageListConfigDTO.Builder.builder()
                        .fields(ImmutableSet.of())
                        .showMessageRow(false)
                        .build())
                .build();
        final ViewStateEntity viewStateEntity = ViewStateEntity.builder()
                .fields(ImmutableSet.of())
                .titles(Titles.empty())
                .widgets(ImmutableSet.of(widgetEntity))
                .widgetMapping(ImmutableMap.of())
                .widgetPositions(ImmutableMap.of())
                .formatting(FormattingSettings.builder().highlighting(List.of()).build())
                .displayModeSettings(DisplayModeSettings.empty())
                .build();
        final ViewEntity entity = ViewEntity.builder()
                .type(ViewEntity.Type.SEARCH)
                .summary(ValueReference.of("summary"))
                .title(ValueReference.of("title"))
                .description(ValueReference.of("description"))
                .search(searchEntity)
                .properties(ImmutableSet.of())
                .requires(ImmutableMap.of())
                .state(ImmutableMap.of("id", viewStateEntity))
                .createdAt(DateTime.now(DateTimeZone.UTC))
                .build();

        objectMapper.registerSubtypes(new NamedType(MessageListConfigDTO.class, MessageListConfigDTO.NAME));
        return EntityV1.builder()
                .id(ModelId.of("1"))
                .type(ModelTypes.SEARCH_V1)
                .data(objectMapper.convertValue(entity, JsonNode.class))
                .constraints(ImmutableSet.of())
                .build();
    }

    private Entity createTestGelfUDPEntity() {
        final InputEntity entity = InputEntity.create(
                ValueReference.of("myGelfUDP"),
                new ReferenceMap(),
                ImmutableMap.of(),
                ValueReference.of("org.graylog2.inputs.gelf.udp.GELFUDPInput"),
                ValueReference.of(true),
                new ArrayList<>());
        return EntityV1.builder()
                .id(ModelId.of("1"))
                .type(ModelTypes.INPUT_V1)
                .data(objectMapper.convertValue(entity, JsonNode.class))
                .constraints(ImmutableSet.of())
                .build();
    }

    private Stream createTestStream(String id) {
        final ImmutableMap<String, Object> streamFields = ImmutableMap.of(
                StreamImpl.FIELD_TITLE, "Stream Title",
                StreamImpl.FIELD_DESCRIPTION, "Stream Description",
                StreamImpl.FIELD_DISABLED, false
        );

        final ImmutableMap<String, Object> streamRuleFields = ImmutableMap.<String, Object>builder()
                .put("_id", "1234567890")
                .put(StreamRuleImpl.FIELD_TYPE, StreamRuleType.EXACT.getValue())
                .put(StreamRuleImpl.FIELD_DESCRIPTION, "description")
                .put(StreamRuleImpl.FIELD_FIELD, "field")
                .put(StreamRuleImpl.FIELD_VALUE, "value")
                .put(StreamRuleImpl.FIELD_INVERTED, false)
                .put(StreamRuleImpl.FIELD_STREAM_ID, "1234567890")
                .build();
        final ImmutableList<StreamRule> streamRules = ImmutableList.of(
                new StreamRuleMock(streamRuleFields)
        );
        final ImmutableSet<Output> outputs = ImmutableSet.of();
        final ObjectId streamId = new ObjectId(id);
        return new StreamMock(streamId, streamFields, streamRules, outputs, null);
    }

    private EventDefinitionDto createTestEventDefinitionDto() {
        return EventDefinitionDto.builder()
                .id("id")
                .title("Test")
                .description("A test event definition")
                .config(TestEventProcessorConfig.builder()
                        .message("This is a test event processor")
                        .searchWithinMs(1000)
                        .executeEveryMs(1000)
                        .build())
                .priority(3)
                .alert(false)
                .notificationSettings(EventNotificationSettings.withGracePeriod(60000))
                .keySpec(ImmutableList.of("a", "b"))
                .notifications(ImmutableList.of())
                .build();
    }
}
