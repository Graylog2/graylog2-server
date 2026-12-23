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
package org.graylog2.rest.resources.system.indexer;

import com.google.common.eventbus.EventBus;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.model.Aggregates;
import com.mongodb.client.model.Field;
import com.mongodb.client.model.Filters;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.ClientErrorException;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.NotFoundException;
import org.apache.shiro.subject.Subject;
import org.bson.BsonDocument;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;
import org.graylog2.cluster.lock.AlreadyLockedException;
import org.graylog2.cluster.lock.RefreshingLockService;
import org.graylog2.database.PaginatedList;
import org.graylog2.database.filtering.DbSortResolver;
import org.graylog2.datatiering.DataTieringConfig;
import org.graylog2.indexer.indexset.DefaultIndexSetConfig;
import org.graylog2.indexer.indexset.IndexSet;
import org.graylog2.indexer.indexset.IndexSetCategory;
import org.graylog2.indexer.indexset.IndexSetCategoryCounts;
import org.graylog2.indexer.indexset.IndexSetConfig;
import org.graylog2.indexer.indexset.IndexSetService;
import org.graylog2.indexer.indexset.IndexSetStatsCreator;
import org.graylog2.indexer.indexset.KeptField;
import org.graylog2.indexer.indexset.KeptFieldsCollector;
import org.graylog2.indexer.indexset.MongoIndexSet;
import org.graylog2.indexer.indexset.MongoIndexSetService;
import org.graylog2.indexer.indexset.PaginatedIndexSetService;
import org.graylog2.indexer.indexset.registry.IndexSetRegistry;
import org.graylog2.indexer.indexset.restrictions.IndexSetRestrictionsService;
import org.graylog2.indexer.indexset.validation.IndexSetValidator;
import org.graylog2.indexer.indices.Indices;
import org.graylog2.indexer.indices.jobs.IndexSetCleanupJob;
import org.graylog2.indexer.retention.strategies.NoopRetentionStrategy;
import org.graylog2.indexer.retention.strategies.NoopRetentionStrategyConfig;
import org.graylog2.indexer.rotation.strategies.MessageCountRotationStrategy;
import org.graylog2.indexer.rotation.strategies.MessageCountRotationStrategyConfig;
import org.graylog2.indexer.template.IgnoreIndexTemplate;
import org.graylog2.indexer.template.IndexMappingFactory;
import org.graylog2.plugin.cluster.ClusterConfigService;
import org.graylog2.rest.models.SortOrder;
import org.graylog2.rest.models.system.indices.DataTieringStatusService;
import org.graylog2.rest.models.tools.responses.PageListResponse;
import org.graylog2.rest.resources.entities.AttributeSortSpec;
import org.graylog2.rest.resources.entities.EntityAttribute;
import org.graylog2.rest.resources.entities.FilterOption;
import org.graylog2.rest.resources.system.indexer.requests.IndexSetCreationRequest;
import org.graylog2.rest.resources.system.indexer.requests.IndexSetUpdateRequest;
import org.graylog2.rest.resources.system.indexer.responses.IndexSetOverviewResponse;
import org.graylog2.rest.resources.system.indexer.responses.IndexSetResponse;
import org.graylog2.rest.resources.system.indexer.responses.IndexSetStats;
import org.graylog2.rest.resources.system.indexer.responses.IndexSetsResponse;
import org.graylog2.shared.bindings.GuiceInjectorHolder;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.graylog2.shared.security.EntityPermissionsUtils;
import org.graylog2.shared.security.RestPermissions;
import org.graylog2.streams.StreamService;
import org.graylog2.system.jobs.LegacySystemJobManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.graylog2.rest.resources.system.indexer.IndexSetTestUtils.createIndexSetConfig;
import static org.hamcrest.CoreMatchers.containsString;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.WARN)
public class IndexSetsResourceTest {

    @Mock
    private Indices indices;
    @Mock
    private IndexSetService indexSetService;
    @Mock
    private IndexSetRegistry indexSetRegistry;
    @Mock
    private IndexSetValidator indexSetValidator;
    @Mock
    private IndexSetCleanupJob.Factory indexSetCleanupJobFactory;
    @Mock
    private IndexSetStatsCreator indexSetStatsCreator;
    @Mock
    private LegacySystemJobManager systemJobManager;
    @Mock
    private ClusterConfigService clusterConfigService;
    @Mock
    private IndexSetRestrictionsService indexSetRestrictionsService;
    @Mock
    private RefreshingLockService.Factory lockServiceFactory;
    @Mock
    private PaginatedIndexSetService paginatedIndexSetService;
    @Mock
    private StreamService streamService;
    @Mock
    private EntityPermissionsUtils entityPermissionsUtils;
    @Mock
    private RefreshingLockService lockService;
    @Mock
    private KeptFieldsCollector keptFieldsCollector;
    @Mock
    private MongoIndexSet.Factory mongoIndexSetFactory;
    @Mock
    private IndexMappingFactory indexMappingFactory;

    public IndexSetsResourceTest() {
        GuiceInjectorHolder.createInjector(Collections.emptyList());
    }

    private IndexSetsResource indexSetsResource;

    private Predicate<String> permissionCheck;

    @BeforeEach
    public void setUp() throws Exception {
        this.permissionCheck = permission -> true;
        when(mongoIndexSetFactory.create(any())).thenReturn(mock(IndexSet.class));
        this.indexSetsResource = createIndexSetsResource(Set.of(), Set.of());
        when(indexSetRestrictionsService.createIndexSetConfig(any(), anyBoolean())).then(invocationOnMock -> {
            IndexSetCreationRequest request = invocationOnMock.getArgument(0);
            return request.toIndexSetConfig(true, null);
        });
        when(indexSetRestrictionsService.updateIndexSetConfig(any(), any(), anyBoolean())).then(invocationOnMock -> {
            IndexSetUpdateRequest request = invocationOnMock.getArgument(0);
            IndexSetConfig config = invocationOnMock.getArgument(1);
            return request.toIndexSetConfig(config);
        });
    }

    private void notPermitted() {
        this.permissionCheck = permission -> false;
    }

    private void permitOnly(final String... permissions) {
        final Set<String> granted = Set.of(permissions);
        this.permissionCheck = granted::contains;
    }

    @Test
    public void list() {
        final IndexSetConfig indexSetConfig = createIndexSetConfig();
        when(indexSetService.findAll()).thenReturn(Collections.singletonList(indexSetConfig));

        final IndexSetsResponse list = indexSetsResource.list(0, 0, false, true);

        verify(indexSetService, times(1)).findAll();
        verify(indexSetService, times(1)).getDefault();
        verifyNoMoreInteractions(indexSetService);

        assertThat(list.total()).isEqualTo(1);
        assertThat(list.indexSets()).containsExactly(IndexSetResponse.fromIndexSetConfig(indexSetConfig, false, null));
    }

    @Test
    public void listWithOnlyOpenFilters() {
        final IndexSetConfig indexA = createIndexSetConfig("a", "title");
        final IndexSetConfig indexB = createIndexSetConfig("b", "title");
        final IndexSetConfig indexC = createIndexSetConfig("c", "title");
        when(indexSetService.findAll()).thenReturn(List.of(indexA, indexB, indexC));

        indexSetsResource = createIndexSetsResource(Set.of(
                () -> indexSetConfig -> !Objects.equals(indexSetConfig.id(), indexB.id()),
                () -> indexSetConfig -> !Objects.equals(indexSetConfig.id(), indexC.id())
        ), Set.of());
        final IndexSetsResponse filteredList = indexSetsResource.list(0, 0, false, true);
        final IndexSetsResponse unfilteredList = indexSetsResource.list(0, 0, false, false);

        assertThat(filteredList.indexSets()).containsExactly(IndexSetResponse.fromIndexSetConfig(indexA, false, null));
        assertThat(unfilteredList.indexSets()).containsExactly(
                IndexSetResponse.fromIndexSetConfig(indexA, false, null),
                IndexSetResponse.fromIndexSetConfig(indexB, false, null),
                IndexSetResponse.fromIndexSetConfig(indexC, false, null)
        );
    }

    @Test
    public void listDenied() {
        notPermitted();

        final IndexSetConfig indexSetConfig = createIndexSetConfig("id", "title");
        when(indexSetService.findAll()).thenReturn(Collections.singletonList(indexSetConfig));

        final IndexSetsResponse list = indexSetsResource.list(0, 0, false, true);

        verify(indexSetService, times(1)).findAll();
        verify(indexSetService, times(1)).getDefault();
        verifyNoMoreInteractions(indexSetService);

        assertThat(list.total()).isZero();
        assertThat(list.indexSets()).isEmpty();
    }

    @Test
    public void list0() {
        when(indexSetService.findAll()).thenReturn(Collections.emptyList());

        final IndexSetsResponse list = indexSetsResource.list(0, 0, false, true);

        verify(indexSetService, times(1)).findAll();
        verify(indexSetService, times(1)).getDefault();
        verifyNoMoreInteractions(indexSetService);

        assertThat(list.total()).isZero();
        assertThat(list.indexSets()).isEmpty();
    }

    @Test
    public void get0() {
        when(indexSetService.get("id")).thenReturn(Optional.empty());

        Throwable exception = assertThrows(NotFoundException.class, () ->

                indexSetsResource.get("id"));
        org.hamcrest.MatcherAssert.assertThat(exception.getMessage(), containsString("Couldn't find index set with ID <id>"));
    }

    @Test
    public void getDenied() {
        notPermitted();

        Throwable exception = assertThrows(ForbiddenException.class, () -> {

            try {
                indexSetsResource.get("id");
            } finally {
                verifyNoMoreInteractions(indexSetService);
            }
        });
        org.hamcrest.MatcherAssert.assertThat(exception.getMessage(), containsString("Not authorized to access resource id <id>"));
    }

    @Test
    public void indexSetStatistics() {
        final IndexSet indexSet = mock(IndexSet.class);
        final IndexSetStats indexSetStats = IndexSetStats.create(5L, 23L, 42L);

        when(indexSetRegistry.get("id")).thenReturn(Optional.of(indexSet));
        when(indexSetStatsCreator.getForIndexSet(indexSet)).thenReturn(indexSetStats);

        assertThat(indexSetsResource.indexSetStatistics("id")).isEqualTo(indexSetStats);
    }

    @Test
    public void indexSetStatistics0() {
        when(indexSetRegistry.get("id")).thenReturn(Optional.empty());

        Throwable exception = assertThrows(NotFoundException.class, () -> {

            try {
                indexSetsResource.indexSetStatistics("id");
            } finally {
                verify(indexSetRegistry, times(1)).get("id");
                verifyNoMoreInteractions(indexSetRegistry);
            }
        });
        org.hamcrest.MatcherAssert.assertThat(exception.getMessage(), containsString("Couldn't load index set with ID <id>"));
    }

    @Test
    public void indexSetStatisticsDenied() {
        notPermitted();

        Throwable exception = assertThrows(ForbiddenException.class, () -> {

            try {
                indexSetsResource.indexSetStatistics("id");
            } finally {
                verifyNoMoreInteractions(indexSetRegistry);
            }
        });
        org.hamcrest.MatcherAssert.assertThat(exception.getMessage(), containsString("Not authorized to access resource id <id>"));
    }

    @Test
    public void save() {
        final IndexSetConfig indexSetConfig = IndexSetConfig.create(
                "title",
                "description",
                true, true,
                "prefix",
                1,
                0,
                MessageCountRotationStrategy.class.getCanonicalName(),
                MessageCountRotationStrategyConfig.create(1000),
                NoopRetentionStrategy.class.getCanonicalName(),
                NoopRetentionStrategyConfig.create(1),
                ZonedDateTime.of(2016, 10, 10, 12, 0, 0, 0, ZoneOffset.UTC),
                "standard",
                "prefix-template",
                null,
                1,
                false
        );
        final IndexSetConfig savedIndexSetConfig = indexSetConfig.toBuilder()
                .id("id")
                .build();

        when(indexSetService.save(indexSetConfig)).thenReturn(savedIndexSetConfig);

        IndexSetResponse response = indexSetsResource.save(IndexSetTestUtils.toCreationRequest(indexSetConfig));


        verify(indexSetService, times(1)).save(indexSetConfig);
        verify(indexSetService, times(1)).getDefault();
        verifyNoMoreInteractions(indexSetService);
        assertThat(response).isEqualTo(IndexSetResponse.fromIndexSetConfig(savedIndexSetConfig, false, null));
    }

    @Test
    public void saveWithoutWarmTierRepositoryTakesNoLock() {
        final IndexSetConfig indexSetConfig = configWithDataTiering(mock(DataTieringConfig.class));
        when(indexSetService.save(any())).thenReturn(indexSetConfig);

        indexSetsResource.save(IndexSetTestUtils.toCreationRequest(indexSetConfig));

        verify(indexSetService).save(any());
        verifyNoInteractions(lockServiceFactory);
    }

    @Test
    public void saveHoldsRepositoryLockThroughValidationAndPersistence() throws Exception {
        final IndexSetConfig indexSetConfig = configWithDataTiering(dataTieringWithLockId());
        when(lockServiceFactory.create()).thenReturn(lockService);
        when(indexSetService.save(any())).thenReturn(indexSetConfig);

        indexSetsResource.save(IndexSetTestUtils.toCreationRequest(indexSetConfig));

        final InOrder inOrder = inOrder(lockService, indexSetValidator, indexSetService);
        inOrder.verify(lockService).acquireAndKeepLock("warm-tier-repository/repo1", 1);
        inOrder.verify(indexSetValidator).validate(any(IndexSetConfig.class));
        inOrder.verify(indexSetService).save(any());
        inOrder.verify(lockService).close();
    }

    @Test
    public void saveReturns409WithoutPersistenceOnLockContention() throws Exception {
        final IndexSetConfig indexSetConfig = configWithDataTiering(dataTieringWithLockId());
        when(lockServiceFactory.create()).thenReturn(lockService);
        doThrow(new AlreadyLockedException("locked")).when(lockService).acquireAndKeepLock("warm-tier-repository/repo1", 1);

        final ClientErrorException exception = assertThrows(ClientErrorException.class,
                () -> indexSetsResource.save(IndexSetTestUtils.toCreationRequest(indexSetConfig)));

        assertThat(exception.getResponse().getStatus()).isEqualTo(409);
        verify(indexSetService, never()).save(any());
    }

    @Test
    public void updateReturns409WithoutPersistenceOnLockContention() throws Exception {
        final IndexSetConfig indexSetConfig = configWithDataTiering(dataTieringWithLockId());
        when(indexSetService.get(indexSetConfig.id())).thenReturn(Optional.of(indexSetConfig));
        when(lockServiceFactory.create()).thenReturn(lockService);
        doThrow(new AlreadyLockedException("locked")).when(lockService).acquireAndKeepLock("warm-tier-repository/repo1", 1);

        final ClientErrorException exception = assertThrows(ClientErrorException.class,
                () -> indexSetsResource.update(indexSetConfig.id(), false, IndexSetTestUtils.toUpdateRequest(indexSetConfig)));

        assertThat(exception.getResponse().getStatus()).isEqualTo(409);
        verify(indexSetService, never()).save(any());
    }

    @Test
    public void updateCollectsKeptFieldsWhenDynamicMappingTurnsOff() {
        final IndexSetConfig oldConfig = createIndexSetConfig();
        final IndexSetConfig newConfig = oldConfig.toBuilder().dynamicMappingDisabled(true).build();
        final List<KeptField> keptFields = List.of(new KeptField("vendor_user", Map.of("type", "keyword")));
        when(indexSetService.get(oldConfig.id())).thenReturn(Optional.of(oldConfig));
        when(indexSetService.save(any())).then(invocation -> invocation.getArgument(0));
        when(keptFieldsCollector.collect(any())).thenReturn(keptFields);

        final IndexSetResponse response = indexSetsResource.update(oldConfig.id(), false, IndexSetTestUtils.toUpdateRequest(newConfig));

        assertThat(response.keptFieldsCount()).isEqualTo(1);
    }

    @Test
    public void updateRotatesFromTheSavedConfig() {
        final IndexSetConfig oldConfig = createIndexSetConfig();
        final IndexSetConfig newConfig = oldConfig.toBuilder().fieldLimit(1500).build();
        final IndexSet indexSet = mock(IndexSet.class);
        when(indexSetService.get(oldConfig.id())).thenReturn(Optional.of(oldConfig));
        when(indexSetService.save(any())).then(invocation -> invocation.<IndexSetConfig>getArgument(0).toBuilder().title("saved").build());
        when(mongoIndexSetFactory.create(any())).thenReturn(indexSet);

        indexSetsResource.update(oldConfig.id(), true, IndexSetTestUtils.toUpdateRequest(newConfig));

        verify(mongoIndexSetFactory).create(argThat(config -> "saved".equals(config.title())));
        verify(indexSet).cycle();
    }

    @Test
    public void updateRejectsFieldLimitChangeWithoutIndexTemplate() {
        final IndexSetConfig oldConfig = createIndexSetConfig();
        final IndexSetConfig newConfig = oldConfig.toBuilder().fieldLimit(1500).build();
        when(indexSetService.get(oldConfig.id())).thenReturn(Optional.of(oldConfig));
        when(indexMappingFactory.createIndexMapping(any())).thenThrow(
                new IgnoreIndexTemplate(true, "No enabled pack", "prefix", "template", "type"));

        final BadRequestException exception = assertThrows(BadRequestException.class,
                () -> indexSetsResource.update(oldConfig.id(), false, IndexSetTestUtils.toUpdateRequest(newConfig)));

        assertThat(exception.getMessage()).contains("No enabled pack");
        verify(indexSetService, never()).save(any());
    }

    @Test
    public void updateChecksIndexTemplateOnlyWhenFieldLimitOrDynamicMappingChanges() {
        final IndexSetConfig oldConfig = createIndexSetConfig().toBuilder().fieldLimit(1500).dynamicMappingDisabled(true).build();
        final IndexSetConfig newConfig = oldConfig.toBuilder().replicas(oldConfig.replicas() + 1).build();
        when(indexSetService.get(oldConfig.id())).thenReturn(Optional.of(oldConfig));
        when(indexSetService.save(any())).then(invocation -> invocation.getArgument(0));

        indexSetsResource.update(oldConfig.id(), false, IndexSetTestUtils.toUpdateRequest(newConfig));

        verifyNoInteractions(indexMappingFactory);
    }

    @Test
    public void updateWithRotationNeedsCyclePermission() {
        permissionCheck = permission -> !RestPermissions.DEFLECTOR_CYCLE.equals(permission);
        final IndexSetConfig config = createIndexSetConfig();

        assertThrows(ForbiddenException.class, () -> indexSetsResource.update(config.id(), true, IndexSetTestUtils.toUpdateRequest(config)));

        verify(indexSetService, never()).save(any());
        verifyNoInteractions(mongoIndexSetFactory);
    }

    @Test
    public void updateValidatesBeforeCollectingKeptFields() {
        final IndexSetConfig oldConfig = createIndexSetConfig();
        final IndexSetConfig newConfig = oldConfig.toBuilder().dynamicMappingDisabled(true).build();
        when(indexSetService.get(oldConfig.id())).thenReturn(Optional.of(oldConfig));
        when(indexSetValidator.validate(any(IndexSetConfig.class))).thenReturn(Optional.of(IndexSetValidator.Violation.create("invalid")));

        assertThrows(BadRequestException.class, () -> indexSetsResource.update(oldConfig.id(), false, IndexSetTestUtils.toUpdateRequest(newConfig)));

        verifyNoInteractions(keptFieldsCollector);
    }

    @Test
    public void updateKeepsKeptFieldsWhileDynamicMappingStaysOff() {
        final List<KeptField> keptFields = List.of(new KeptField("vendor_user", Map.of("type", "keyword")));
        final IndexSetConfig oldConfig = createIndexSetConfig().toBuilder().dynamicMappingDisabled(true).keptFields(keptFields).build();
        when(indexSetService.get(oldConfig.id())).thenReturn(Optional.of(oldConfig));
        when(indexSetService.save(any())).then(invocation -> invocation.getArgument(0));

        final IndexSetResponse response = indexSetsResource.update(oldConfig.id(), false, IndexSetTestUtils.toUpdateRequest(oldConfig));

        assertThat(response.keptFieldsCount()).isEqualTo(1);
        verifyNoInteractions(keptFieldsCollector);
    }

    @Test
    public void updateClearsKeptFieldsWhenDynamicMappingTurnsOn() {
        final IndexSetConfig oldConfig = createIndexSetConfig().toBuilder()
                .dynamicMappingDisabled(true)
                .keptFields(List.of(new KeptField("vendor_user", Map.of("type", "keyword"))))
                .build();
        final IndexSetConfig newConfig = oldConfig.toBuilder().dynamicMappingDisabled(false).build();
        when(indexSetService.get(oldConfig.id())).thenReturn(Optional.of(oldConfig));
        when(indexSetService.save(any())).then(invocation -> invocation.getArgument(0));

        final IndexSetResponse response = indexSetsResource.update(oldConfig.id(), false, IndexSetTestUtils.toUpdateRequest(newConfig));

        assertThat(response.keptFieldsCount()).isNull();
        verifyNoInteractions(keptFieldsCollector);
    }

    private static DataTieringConfig dataTieringWithLockId() {
        final DataTieringConfig dataTieringConfig = mock(DataTieringConfig.class);
        when(dataTieringConfig.repositoryLockId()).thenReturn(Optional.of("warm-tier-repository/repo1"));
        return dataTieringConfig;
    }

    private static IndexSetConfig configWithDataTiering(DataTieringConfig dataTieringConfig) {
        return createIndexSetConfig().toBuilder().dataTieringConfig(dataTieringConfig).build();
    }

    @Test
    @Disabled("Currently doesn't work with @RequiresPermissions")
    public void saveDenied() {
        notPermitted();

        final IndexSetConfig indexSetConfig = IndexSetConfig.create(
                "title",
                "description",
                true, true,
                "prefix",
                1,
                0,
                MessageCountRotationStrategy.class.getCanonicalName(),
                MessageCountRotationStrategyConfig.create(1000),
                NoopRetentionStrategy.class.getCanonicalName(),
                NoopRetentionStrategyConfig.create(1),
                ZonedDateTime.of(2016, 10, 10, 12, 0, 0, 0, ZoneOffset.UTC),
                "standard",
                "index-template",
                null,
                1,
                false
        );

        Throwable exception = assertThrows(ForbiddenException.class, () -> {

            try {
                indexSetsResource.save(IndexSetTestUtils.toCreationRequest(indexSetConfig));
            } finally {
                verifyNoMoreInteractions(indexSetService);
            }
        });
        org.hamcrest.MatcherAssert.assertThat(exception.getMessage(), containsString("Not authorized to access resource id <id>"));
    }

    @Test
    public void updateDenied() {
        notPermitted();
        final IndexSetConfig indexSetConfig = createIndexSetConfig("id", "title");

        Throwable exception = assertThrows(ForbiddenException.class, () -> {

            try {
                indexSetsResource.update("wrong-id", false, IndexSetTestUtils.toUpdateRequest(indexSetConfig));
            } finally {
                verifyNoMoreInteractions(indexSetService);
            }
        });
        org.hamcrest.MatcherAssert.assertThat(exception.getMessage(), containsString("Not authorized to access resource id <wrong-id>"));
    }

    @Test
    public void updateFailsWhenDefaultSetIsSetReadOnly() {
        final String defaultIndexSetId = "defaultIndexSet";
        final IndexSetConfig defaultIndexSetConfig = IndexSetConfig.create(
                defaultIndexSetId,
                "title",
                "description",
                true, true,
                "prefix",
                1,
                0,
                MessageCountRotationStrategy.class.getCanonicalName(),
                MessageCountRotationStrategyConfig.create(1000),
                NoopRetentionStrategy.class.getCanonicalName(),
                NoopRetentionStrategyConfig.create(1),
                ZonedDateTime.of(2016, 10, 10, 12, 0, 0, 0, ZoneOffset.UTC),
                "standard",
                "index-template",
                null,
                1,
                false
        );

        when(indexSetService.getDefault()).thenReturn(defaultIndexSetConfig);
        when(indexSetService.get(defaultIndexSetId)).thenReturn(Optional.of(defaultIndexSetConfig));

        final IndexSetConfig defaultIndexSetConfigSetReadOnly = defaultIndexSetConfig.toBuilder().isWritable(false).build();

        Throwable exception = assertThrows(ClientErrorException.class, () -> {

            try {
                indexSetsResource.update("defaultIndexSet", false, IndexSetTestUtils.toUpdateRequest(defaultIndexSetConfigSetReadOnly));
            } finally {
                verify(indexSetService, never()).save(any());
            }
        });
        org.hamcrest.MatcherAssert.assertThat(exception.getMessage(), containsString("Default index set must be writable."));
    }

    @Test
    public void delete() throws Exception {
        final IndexSet indexSet = mock(IndexSet.class);
        final IndexSetConfig indexSetConfig = mock(IndexSetConfig.class);

        lenient().when(indexSet.getConfig()).thenReturn(indexSetConfig);
        when(indexSetRegistry.get("id")).thenReturn(Optional.of(indexSet));
        when(indexSetCleanupJobFactory.create(indexSet)).thenReturn(mock(IndexSetCleanupJob.class));
        when(indexSetRegistry.getDefault()).thenReturn(null);
        when(indexSetService.delete("id")).thenReturn(1);

        indexSetsResource.delete("id", false);
        indexSetsResource.delete("id", true);

        verify(indexSetRegistry, times(2)).getDefault();
        verify(indexSetService, times(2)).delete("id");
        verify(systemJobManager, times(1)).submit(any(IndexSetCleanupJob.class));
        verifyNoMoreInteractions(indexSetService);
    }

    @Test
    public void delete0() {
        final IndexSet indexSet = mock(IndexSet.class);
        final IndexSetConfig indexSetConfig = mock(IndexSetConfig.class);

        when(indexSet.getConfig()).thenReturn(indexSetConfig);
        when(indexSetRegistry.getDefault()).thenReturn(null);
        when(indexSetRegistry.get("id")).thenReturn(Optional.of(indexSet));
        when(indexSetService.delete("id")).thenReturn(0);

        Throwable exception = assertThrows(NotFoundException.class, () -> {

            try {
                indexSetsResource.delete("id", false);
            } finally {
                verify(indexSetRegistry, times(1)).getDefault();
                verify(indexSetService, times(1)).delete("id");
                verifyNoMoreInteractions(indexSetService);
            }
        });
        org.hamcrest.MatcherAssert.assertThat(exception.getMessage(), containsString("Couldn't delete index set with ID <id>"));
    }

    @Test
    public void deleteDefaultIndexSet() {
        final IndexSet indexSet = mock(IndexSet.class);
        final IndexSetConfig indexSetConfig = mock(IndexSetConfig.class);

        when(indexSet.getConfig()).thenReturn(indexSetConfig);
        when(indexSetRegistry.getDefault()).thenReturn(indexSet);
        when(indexSetRegistry.get("id")).thenReturn(Optional.of(indexSet));
        when(indexSetCleanupJobFactory.create(indexSet)).thenReturn(mock(IndexSetCleanupJob.class));
        when(indexSetService.delete("id")).thenReturn(1);

        assertThrows(BadRequestException.class, () -> {

            indexSetsResource.delete("id", false);
            indexSetsResource.delete("id", true);

            verify(indexSetService, never()).delete("id");
            verify(systemJobManager, never()).submit(any(IndexSetCleanupJob.class));
            verifyNoMoreInteractions(indexSetService);
        });
    }

    @Test
    public void deleteDenied() {
        notPermitted();

        Throwable exception = assertThrows(ForbiddenException.class, () -> {

            try {
                indexSetsResource.delete("id", false);
            } finally {
                verifyNoMoreInteractions(indexSetService);
            }
        });
        org.hamcrest.MatcherAssert.assertThat(exception.getMessage(), containsString("Not authorized to access resource id <id>"));
    }

    @Test
    public void globalStatsDenied() {
        notPermitted();

        Throwable exception = assertThrows(ForbiddenException.class, () -> {

            try {
                indexSetsResource.globalStats();
            } finally {
                verifyNoMoreInteractions(indexSetService);
            }
        });
        org.hamcrest.MatcherAssert.assertThat(exception.getMessage(), containsString("Not authorized"));
    }

    @Test
    public void setDefaultMakesIndexDefaultIfWritable() {
        final String indexSetId = "newDefaultIndexSetId";
        final IndexSet indexSet = mock(IndexSet.class);
        final IndexSetConfig indexSetConfig = IndexSetConfig.create(
                indexSetId,
                "title",
                "description",
                true, true,
                "prefix",
                1,
                0,
                MessageCountRotationStrategy.class.getCanonicalName(),
                MessageCountRotationStrategyConfig.create(1000),
                NoopRetentionStrategy.class.getCanonicalName(),
                NoopRetentionStrategyConfig.create(1),
                ZonedDateTime.of(2016, 10, 10, 12, 0, 0, 0, ZoneOffset.UTC),
                "standard",
                "index-template",
                null,
                1,
                false
        );

        lenient().when(indexSet.getConfig()).thenReturn(indexSetConfig);
        when(indexSetService.get(indexSetId)).thenReturn(Optional.of(indexSetConfig));

        indexSetsResource.setDefault(indexSetId);

        final ArgumentCaptor<DefaultIndexSetConfig> defaultIndexSetIdCaptor = ArgumentCaptor.forClass(DefaultIndexSetConfig.class);
        verify(clusterConfigService, times(1)).write(defaultIndexSetIdCaptor.capture());

        final DefaultIndexSetConfig defaultIndexSetConfig = defaultIndexSetIdCaptor.getValue();
        assertThat(defaultIndexSetConfig).isNotNull();
        assertThat(defaultIndexSetConfig.defaultIndexSetId()).isEqualTo(indexSetId);
    }

    @Test
    public void setDefaultDoesNotDoAnyThingIfNotPermitted() {
        notPermitted();

        Throwable exception = assertThrows(ForbiddenException.class, () -> {

            try {
                indexSetsResource.setDefault("someIndexSetId");
            } finally {
                verifyNoMoreInteractions(indexSetService);
                verifyNoMoreInteractions(clusterConfigService);
            }
        });
        org.hamcrest.MatcherAssert.assertThat(exception.getMessage(), containsString("Not authorized to access resource id <someIndexSetId>"));
    }

    @Test
    public void setDefaultDoesNotDoAnythingForInvalidId() {
        final String nonExistingIndexSetId = "nonExistingId";

        when(indexSetService.get(nonExistingIndexSetId)).thenReturn(Optional.empty());

        Throwable exception = assertThrows(NotFoundException.class, () -> {

            try {
                indexSetsResource.setDefault(nonExistingIndexSetId);
            } finally {
                verifyNoMoreInteractions(clusterConfigService);
            }
        });
        org.hamcrest.MatcherAssert.assertThat(exception.getMessage(), containsString("Index set <" + nonExistingIndexSetId + "> does not exist"));
    }

    @Test
    public void setDefaultDoesNotDoAnythingIfIndexSetIsNotWritable() {
        final String readOnlyIndexSetId = "newDefaultIndexSetId";
        final IndexSet readOnlyIndexSet = mock(IndexSet.class);
        final IndexSetConfig readOnlyIndexSetConfig = IndexSetConfig.create(
                readOnlyIndexSetId,
                "title",
                "description",
                false, null,
                "prefix",
                1,
                0,
                MessageCountRotationStrategy.class.getCanonicalName(),
                MessageCountRotationStrategyConfig.create(1000),
                NoopRetentionStrategy.class.getCanonicalName(),
                NoopRetentionStrategyConfig.create(1),
                ZonedDateTime.of(2016, 10, 10, 12, 0, 0, 0, ZoneOffset.UTC),
                "standard",
                "index-template",
                null,
                1,
                false
        );

        when(readOnlyIndexSet.getConfig()).thenReturn(readOnlyIndexSetConfig);
        when(indexSetService.get(readOnlyIndexSetId)).thenReturn(Optional.of(readOnlyIndexSetConfig));

        Throwable exception = assertThrows(ClientErrorException.class, () -> {

            try {
                indexSetsResource.setDefault(readOnlyIndexSetId);
            } finally {
                verifyNoMoreInteractions(clusterConfigService);
            }
        });
        org.hamcrest.MatcherAssert.assertThat(exception.getMessage(), containsString("Index set not eligible as default"));
    }

    @Test
    public void setDefaultDoesNotDoAnythingIfIndexSetIsNotEligibleAsDefault() {
        final String readOnlyIndexSetId = "newDefaultIndexSetId";
        final IndexSet readOnlyIndexSet = mock(IndexSet.class);
        final IndexSetConfig readOnlyIndexSetConfig = IndexSetConfig.create(
                readOnlyIndexSetId,
                "title",
                "description",
                true, false,
                "prefix",
                1,
                0,
                MessageCountRotationStrategy.class.getCanonicalName(),
                MessageCountRotationStrategyConfig.create(1000),
                NoopRetentionStrategy.class.getCanonicalName(),
                NoopRetentionStrategyConfig.create(1),
                ZonedDateTime.of(2016, 10, 10, 12, 0, 0, 0, ZoneOffset.UTC),
                "standard",
                "index-template",
                "failures",
                1,
                false
        );

        when(readOnlyIndexSet.getConfig()).thenReturn(readOnlyIndexSetConfig);
        when(indexSetService.get(readOnlyIndexSetId)).thenReturn(Optional.of(readOnlyIndexSetConfig));

        Throwable exception = assertThrows(ClientErrorException.class, () -> {

            try {
                indexSetsResource.setDefault(readOnlyIndexSetId);
            } finally {
                verifyNoMoreInteractions(clusterConfigService);
            }
        });
        org.hamcrest.MatcherAssert.assertThat(exception.getMessage(), containsString("Index set not eligible as default"));
    }

    @Test
    public void testSearchIndexSets() {
        final IndexSetConfig indexSetConfig = createIndexSetConfig("id", "title");
        String searchTitle = "Title";
        when(indexSetService.searchByTitle(searchTitle)).thenReturn(Collections.singletonList(indexSetConfig));
        final IndexSetsResponse firstPage = indexSetsResource.search(searchTitle, 0, 0, false);

        verify(indexSetService, times(1)).searchByTitle(searchTitle);
        verify(indexSetService, times(1)).getDefault();
        verifyNoMoreInteractions(indexSetService);

        assertThat(firstPage.total()).isEqualTo(1);
        assertThat(firstPage.indexSets()).containsExactly(IndexSetResponse.fromIndexSetConfig(indexSetConfig, false, null));

        final IndexSetConfig indexSetConfig2 = createIndexSetConfig("id2", "title2");
        when(indexSetService.searchByTitle(searchTitle)).thenReturn(List.of(indexSetConfig, indexSetConfig2));
        final IndexSetsResponse secondPage = indexSetsResource.search(searchTitle, 1, 0, false);

        assertThat(secondPage.indexSets()).containsExactly(IndexSetResponse.fromIndexSetConfig(indexSetConfig2, false, null));
    }

    @Test
    public void getPageMapsElementsAndMarksTheDefaultIndexSet() {
        grantReadOnAllIndexSets();
        final IndexSetConfig indexSetConfig = createIndexSetConfig("id1", "title1");
        final IndexSetConfig defaultConfig = createIndexSetConfig("id2", "title2");
        when(indexSetService.getDefault()).thenReturn(defaultConfig);
        when(paginatedIndexSetService.findPaginated(any(), any(DbSortResolver.ResolvedSort.class), eq(1), eq(50)))
                .thenReturn(new PaginatedList<>(List.of(indexSetConfig, defaultConfig), 2, 1, 50));
        when(streamService.countByIndexSet(List.of("id1", "id2"))).thenReturn(Map.of("id1", 3L));

        final PageListResponse<IndexSetOverviewResponse> response = indexSetsResource.getPage(1, 50, "", List.of(), "title", SortOrder.ASCENDING);

        assertThat(response.elements()).extracting(IndexSetOverviewResponse::indexSet).containsExactly(
                IndexSetResponse.fromIndexSetConfig(indexSetConfig, false, null),
                IndexSetResponse.fromIndexSetConfig(defaultConfig, true, null));
        assertThat(response.elements()).extracting(IndexSetOverviewResponse::streamCount).containsExactly(3L, 0L);
        assertThat(response.elements()).extracting(IndexSetOverviewResponse::category)
                .containsOnly(IndexSetCategory.of(indexSetConfig).value());
        assertThat(response.elements()).extracting(IndexSetOverviewResponse::canHaveProfile).containsOnly(indexSetConfig.canHaveProfile());
        assertThat(response.total()).isEqualTo(2);
        assertThat(response.paginationInfo().total()).isEqualTo(2);
        assertThat(response.sort()).isEqualTo("title");
        assertThat(response.attributes()).extracting("id").containsExactly(
                "title", "description", "index_prefix", "shards", "replicas", "creation_date", "index_template_type",
                "category", "field_type_profile", "stream_count", "rotation_model");
        assertThat(response.defaults().sort().id()).isEqualTo("title");
    }

    @Test
    public void getPagePagesInTheDatabaseForUsersWhoMayReadAllIndexSets() {
        grantReadOnAllIndexSets();
        when(indexSetService.getDefault()).thenReturn(createIndexSetConfig("id1", "title1"));
        when(paginatedIndexSetService.findPaginated(any(), any(DbSortResolver.ResolvedSort.class), eq(1), eq(50)))
                .thenReturn(PaginatedList.emptyList(1, 50));

        indexSetsResource.getPage(1, 50, "", List.of(), "title", SortOrder.ASCENDING);

        verify(paginatedIndexSetService).findPaginated(any(), any(DbSortResolver.ResolvedSort.class), eq(1), eq(50));
        verify(paginatedIndexSetService, never()).findPaginated(any(), any(), any(), anyInt(), anyInt());
        verify(entityPermissionsUtils).hasReadPermissionForWholeCollection(any(), eq(MongoIndexSetService.COLLECTION_NAME));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void getPageUsesAPermissionPredicateForRestrictedUsers() {
        // The entity-permission mocks answer false by default: no whole-collection read grant.
        notPermitted();
        final IndexSetConfig indexSetConfig = createIndexSetConfig("id1", "title1");
        when(indexSetService.getDefault()).thenReturn(indexSetConfig);
        when(paginatedIndexSetService.findPaginated(any(), any(), any(DbSortResolver.ResolvedSort.class), eq(1), eq(50)))
                .thenReturn(PaginatedList.emptyList(1, 50));
        final ArgumentCaptor<Predicate<IndexSetConfig>> predicateCaptor = ArgumentCaptor.forClass(Predicate.class);

        indexSetsResource.getPage(1, 50, "", List.of(), "title", SortOrder.ASCENDING);

        verify(paginatedIndexSetService).findPaginated(any(), predicateCaptor.capture(), any(DbSortResolver.ResolvedSort.class), eq(1), eq(50));
        assertThat(predicateCaptor.getValue().test(indexSetConfig)).isFalse();
    }

    @Test
    @SuppressWarnings("unchecked")
    public void getPagePredicateHonoursPerEntityReadGrants() {
        permitOnly("indexsets:read:id1");
        final IndexSetConfig readable = createIndexSetConfig("id1", "title1");
        final IndexSetConfig hidden = createIndexSetConfig("id2", "title2");
        when(indexSetService.getDefault()).thenReturn(readable);
        when(paginatedIndexSetService.findPaginated(any(), any(), any(DbSortResolver.ResolvedSort.class), eq(1), eq(50)))
                .thenReturn(PaginatedList.emptyList(1, 50));
        final ArgumentCaptor<Predicate<IndexSetConfig>> predicateCaptor = ArgumentCaptor.forClass(Predicate.class);

        indexSetsResource.getPage(1, 50, "", List.of(), "title", SortOrder.ASCENDING);

        verify(paginatedIndexSetService).findPaginated(any(), predicateCaptor.capture(), any(DbSortResolver.ResolvedSort.class), eq(1), eq(50));
        assertThat(predicateCaptor.getValue().test(readable)).isTrue();
        assertThat(predicateCaptor.getValue().test(hidden)).isFalse();
    }

    @Test
    public void getPageForwardsQueryAndFiltersToTheDatabaseQuery() {
        grantReadOnAllIndexSets();
        when(indexSetService.getDefault()).thenReturn(createIndexSetConfig("id1", "title1"));
        when(paginatedIndexSetService.findPaginated(any(), any(DbSortResolver.ResolvedSort.class), eq(1), eq(50)))
                .thenReturn(PaginatedList.emptyList(1, 50));
        final ArgumentCaptor<Bson> queryCaptor = ArgumentCaptor.forClass(Bson.class);

        indexSetsResource.getPage(1, 50, "graylog", List.of("shards:4", "category:system", "rotation_model:legacy"), "title", SortOrder.ASCENDING);

        verify(paginatedIndexSetService).findPaginated(queryCaptor.capture(), any(DbSortResolver.ResolvedSort.class), eq(1), eq(50));
        final String dbQuery = queryCaptor.getValue()
                .toBsonDocument(BsonDocument.class, MongoClientSettings.getDefaultCodecRegistry())
                .toJson();
        assertThat(dbQuery).contains("\"shards\"").contains("\"title\"").contains("graylog")
                .contains("\"regular\"").contains("\"writable\"").contains("\"data_tiering\"");
    }

    @Test
    public void getPageRejectsFiltersOnAttributesThatAreNotFilterable() {
        assertThrows(BadRequestException.class,
                () -> indexSetsResource.getPage(1, 50, "", List.of("description:foo"), "title", SortOrder.ASCENDING));
    }

    @Test
    public void getPageRejectsUnknownCategoryAndRotationModelValues() {
        assertThrows(BadRequestException.class,
                () -> indexSetsResource.getPage(1, 50, "", List.of("category:nope"), "title", SortOrder.ASCENDING));
        assertThrows(BadRequestException.class,
                () -> indexSetsResource.getPage(1, 50, "", List.of("rotation_model:nope"), "title", SortOrder.ASCENDING));
    }

    @Test
    public void getPageResolvesLookupSortsIntoPipelineStages() {
        grantReadOnAllIndexSets();
        when(indexSetService.getDefault()).thenReturn(createIndexSetConfig("id1", "title1"));
        when(paginatedIndexSetService.findPaginated(any(), any(DbSortResolver.ResolvedSort.class), eq(1), eq(50)))
                .thenReturn(PaginatedList.emptyList(1, 50));
        final ArgumentCaptor<DbSortResolver.ResolvedSort> sortCaptor = ArgumentCaptor.forClass(DbSortResolver.ResolvedSort.class);

        indexSetsResource.getPage(1, 50, "", List.of(), "stream_count", SortOrder.DESCENDING);
        indexSetsResource.getPage(1, 50, "", List.of(), "field_type_profile", SortOrder.ASCENDING);
        indexSetsResource.getPage(1, 50, "", List.of(), "title", SortOrder.ASCENDING);

        verify(paginatedIndexSetService, times(3)).findPaginated(any(), sortCaptor.capture(), eq(1), eq(50));
        assertThat(sortCaptor.getAllValues()).extracting(DbSortResolver.ResolvedSort::needsPipeline).containsExactly(true, true, false);
    }

    @Test
    public void getPageAppendsPluginAttributesAndSortsByThem() {
        grantReadOnAllIndexSets();
        when(indexSetService.getDefault()).thenReturn(createIndexSetConfig("id1", "title1"));
        when(paginatedIndexSetService.findPaginated(any(), any(DbSortResolver.ResolvedSort.class), eq(1), eq(50)))
                .thenReturn(PaginatedList.emptyList(1, 50));
        final EntityAttribute pluginAttribute = EntityAttribute.builder().id("plugin_attribute").title("Plugin attribute")
                .sortSpec(new AttributeSortSpec(List.of(Aggregates.set(new Field<>("_sort_plugin", 1))), "_sort_plugin",
                        List.of(Aggregates.unset("_sort_plugin"))))
                .build();
        indexSetsResource = createIndexSetsResource(Set.of(), Set.of(() -> () -> List.of(pluginAttribute)));
        final ArgumentCaptor<DbSortResolver.ResolvedSort> sortCaptor = ArgumentCaptor.forClass(DbSortResolver.ResolvedSort.class);

        final PageListResponse<IndexSetOverviewResponse> response =
                indexSetsResource.getPage(1, 50, "", List.of(), "plugin_attribute", SortOrder.ASCENDING);

        verify(paginatedIndexSetService).findPaginated(any(), sortCaptor.capture(), eq(1), eq(50));
        assertThat(sortCaptor.getValue().needsPipeline()).isTrue();
        assertThat(sortCaptor.getValue().sort()
                .toBsonDocument(BsonDocument.class, MongoClientSettings.getDefaultCodecRegistry())
                .containsKey("_sort_plugin")).isTrue();
        assertThat(response.attributes()).extracting(EntityAttribute::id).endsWith("rotation_model", "plugin_attribute");
    }

    @Test
    public void getPagePutsPluginValuesOnTheirRows() {
        grantReadOnAllIndexSets();
        final IndexSetConfig first = createIndexSetConfig("id1", "title1");
        final IndexSetConfig second = createIndexSetConfig("id2", "title2");
        when(indexSetService.getDefault()).thenReturn(first);
        when(paginatedIndexSetService.findPaginated(any(), any(DbSortResolver.ResolvedSort.class), eq(1), eq(50)))
                .thenReturn(new PaginatedList<>(List.of(first, second), 2, 1, 50));
        final EntityAttribute pluginAttribute = EntityAttribute.builder().id("plugin_days").title("Plugin days").sortable(false).build();
        final List<List<IndexSetConfig>> pagesSeen = new ArrayList<>();
        final IndexSetOverviewAttributeProvider provider = () -> new IndexSetOverviewAttributeProvider.PageAttributes() {
            @Override
            public List<EntityAttribute> attributes() {
                return List.of(pluginAttribute);
            }

            @Override
            public Map<String, Map<String, Object>> values(List<IndexSetConfig> page) {
                pagesSeen.add(page);
                final Map<String, Object> none = new HashMap<>();
                none.put("plugin_days", null);
                return Map.of("id1", Map.of("plugin_days", 30), "id2", none);
            }
        };
        indexSetsResource = createIndexSetsResource(Set.of(), Set.of(provider));

        final PageListResponse<IndexSetOverviewResponse> response =
                indexSetsResource.getPage(1, 50, "", List.of(), "title", SortOrder.ASCENDING);

        // The provider sees the whole page once, so it can read shared state a single time.
        assertThat(pagesSeen).containsExactly(List.of(first, second));
        assertThat(response.elements()).extracting(IndexSetOverviewResponse::pluginValues).containsExactly(
                Map.of("plugin_days", 30), Collections.singletonMap("plugin_days", null));
    }

    @Test
    public void getPageFiltersPluginAttributesThroughTheirOwnFilterCreator() {
        grantReadOnAllIndexSets();
        when(indexSetService.getDefault()).thenReturn(createIndexSetConfig("id1", "title1"));
        when(paginatedIndexSetService.findPaginated(any(), any(DbSortResolver.ResolvedSort.class), eq(1), eq(50)))
                .thenReturn(PaginatedList.emptyList(1, 50));
        final String matchingId = "66a0000000000000000000a1";
        final EntityAttribute pluginAttribute = EntityAttribute.builder().id("plugin_attribute").title("Plugin attribute")
                .sortable(false).filterable(true)
                .filterOptions(Set.of(FilterOption.create("yes", "Yes")))
                .bsonFilterCreator((field, value) -> Filters.eq("_id", new ObjectId(matchingId)))
                .build();
        indexSetsResource = createIndexSetsResource(Set.of(), Set.of(() -> () -> List.of(pluginAttribute)));
        final ArgumentCaptor<Bson> queryCaptor = ArgumentCaptor.forClass(Bson.class);

        indexSetsResource.getPage(1, 50, "", List.of("plugin_attribute:yes"), "title", SortOrder.ASCENDING);

        verify(paginatedIndexSetService).findPaginated(queryCaptor.capture(), any(DbSortResolver.ResolvedSort.class), eq(1), eq(50));
        final String dbQuery = queryCaptor.getValue()
                .toBsonDocument(BsonDocument.class, MongoClientSettings.getDefaultCodecRegistry())
                .toJson();
        assertThat(dbQuery).contains("\"_id\"").contains(matchingId);
    }

    @Test
    public void getPageAsksEveryProviderOncePerRequest() {
        grantReadOnAllIndexSets();
        when(indexSetService.getDefault()).thenReturn(createIndexSetConfig("id1", "title1"));
        when(paginatedIndexSetService.findPaginated(any(), any(DbSortResolver.ResolvedSort.class), eq(1), eq(50)))
                .thenReturn(PaginatedList.emptyList(1, 50));
        final IndexSetOverviewAttributeProvider provider = mock(IndexSetOverviewAttributeProvider.class);
        when(provider.forPage()).thenReturn(List::of);
        indexSetsResource = createIndexSetsResource(Set.of(), Set.of(provider));

        indexSetsResource.getPage(1, 50, "", List.of(), "title", SortOrder.ASCENDING);
        indexSetsResource.getPage(1, 50, "", List.of(), "title", SortOrder.ASCENDING);

        // One reading per page request: the sort, the filter and the values of a page come from the same one.
        verify(provider, times(2)).forPage();
    }

    @Test
    public void getPageWithoutPluginAttributesKeepsTheBuiltInOnes() {
        grantReadOnAllIndexSets();
        when(indexSetService.getDefault()).thenReturn(createIndexSetConfig("id1", "title1"));
        when(paginatedIndexSetService.findPaginated(any(), any(DbSortResolver.ResolvedSort.class), eq(1), eq(50)))
                .thenReturn(PaginatedList.emptyList(1, 50));

        final PageListResponse<IndexSetOverviewResponse> response =
                indexSetsResource.getPage(1, 50, "", List.of(), "title", SortOrder.ASCENDING);

        assertThat(response.attributes()).containsExactlyElementsOf(IndexSetsResource.builtInAttributes());
    }

    @Test
    public void getCategoryCountsCountsTheWholeCollectionForUsersWhoMayReadAllIndexSets() {
        grantReadOnAllIndexSets();
        final IndexSetCategoryCounts counts = new IndexSetCategoryCounts(7, 2, 3, 2);
        when(paginatedIndexSetService.countCategories()).thenReturn(counts);

        assertThat(indexSetsResource.getCategoryCounts()).isEqualTo(counts);
        verify(paginatedIndexSetService, never()).countCategories(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    public void getCategoryCountsUsesAPermissionPredicateForRestrictedUsers() {
        permitOnly("indexsets:read:id1");
        final IndexSetCategoryCounts counts = new IndexSetCategoryCounts(1, 1, 0, 0);
        when(paginatedIndexSetService.countCategories(any())).thenReturn(counts);
        final ArgumentCaptor<Predicate<IndexSetConfig>> predicateCaptor = ArgumentCaptor.forClass(Predicate.class);

        assertThat(indexSetsResource.getCategoryCounts()).isEqualTo(counts);

        verify(paginatedIndexSetService).countCategories(predicateCaptor.capture());
        verify(paginatedIndexSetService, never()).countCategories();
        assertThat(predicateCaptor.getValue().test(createIndexSetConfig("id1", "title1"))).isTrue();
        assertThat(predicateCaptor.getValue().test(createIndexSetConfig("id2", "title2"))).isFalse();
    }

    @Test
    public void overviewResponseSerializesAsOneFlatObject() throws Exception {
        final IndexSetConfig indexSetConfig = createIndexSetConfig("id1", "title1");

        final Map<String, Object> pluginValues = new HashMap<>();
        pluginValues.put("plugin_days", 90);
        pluginValues.put("plugin_empty", null);

        final String json = new ObjectMapperProvider().get()
                .writeValueAsString(IndexSetOverviewResponse.create(indexSetConfig, true, 2, pluginValues));

        assertThat(json)
                .contains("\"title\":\"title1\"")
                .contains("\"default\":true")
                .contains("\"stream_count\":2")
                .contains("\"can_have_profile\":")
                .contains("\"category\":\"" + IndexSetCategory.of(indexSetConfig).value() + "\"")
                // Plugin values are fields of the row itself, named after their attribute, with null kept.
                .contains("\"plugin_days\":90")
                .contains("\"plugin_empty\":null")
                .doesNotContain("\"indexSet\"")
                .doesNotContain("\"pluginValues\"");
    }

    private void grantReadOnAllIndexSets() {
        when(entityPermissionsUtils.hasReadPermissionForWholeCollection(any(), eq(MongoIndexSetService.COLLECTION_NAME))).thenReturn(true);
    }

    private TestResource createIndexSetsResource(Set<OpenIndexSetFilterFactory> openIndexSetFilterFactories,
                                                 Set<IndexSetOverviewAttributeProvider> attributeProviders) {
        return new TestResource(indices, indexSetService, indexSetRegistry, indexSetValidator, indexSetCleanupJobFactory,
                indexSetStatsCreator, clusterConfigService, systemJobManager, permission -> permissionCheck.test(permission), openIndexSetFilterFactories,
                attributeProviders, indexSetRestrictionsService, lockServiceFactory, paginatedIndexSetService, streamService, entityPermissionsUtils,
                keptFieldsCollector, mongoIndexSetFactory, indexMappingFactory);
    }

    private static class TestResource extends IndexSetsResource {

        private final Predicate<String> permissionCheck;

        TestResource(Indices indices, IndexSetService indexSetService, IndexSetRegistry indexSetRegistry,
                     IndexSetValidator indexSetValidator, IndexSetCleanupJob.Factory indexSetCleanupJobFactory,
                     IndexSetStatsCreator indexSetStatsCreator, ClusterConfigService clusterConfigService,
                     LegacySystemJobManager systemJobManager, Predicate<String> permissionCheck,
                     Set<OpenIndexSetFilterFactory> openIndexSetFilterFactories,
                     Set<IndexSetOverviewAttributeProvider> attributeProviders, IndexSetRestrictionsService indexSetRestrictionsService,
                     RefreshingLockService.Factory lockServiceFactory, PaginatedIndexSetService paginatedIndexSetService,
                     StreamService streamService, EntityPermissionsUtils entityPermissionsUtils,
                     KeptFieldsCollector keptFieldsCollector, MongoIndexSet.Factory mongoIndexSetFactory,
                     IndexMappingFactory indexMappingFactory) {
            super(indices, indexSetService, indexSetRegistry, indexSetValidator, indexSetCleanupJobFactory,
                    indexSetStatsCreator, clusterConfigService, systemJobManager, mock(DataTieringStatusService.class),
                    openIndexSetFilterFactories, attributeProviders, indexSetRestrictionsService,
                    mock(EventBus.class), lockServiceFactory, paginatedIndexSetService, streamService, entityPermissionsUtils,
                    keptFieldsCollector, mongoIndexSetFactory, indexMappingFactory);
            this.permissionCheck = permissionCheck;
        }

        @Override
        protected Subject getSubject() {
            final Subject mockSubject = mock(Subject.class);
            lenient().when(mockSubject.isPermitted(anyString())).thenAnswer(invocation -> permissionCheck.test(invocation.getArgument(0)));
            lenient().when(mockSubject.getPrincipal()).thenReturn("test-user");
            return mockSubject;
        }
    }
}
