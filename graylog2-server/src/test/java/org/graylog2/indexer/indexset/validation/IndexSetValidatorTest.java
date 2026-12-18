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
package org.graylog2.indexer.indexset.validation;

import org.graylog2.configuration.ElasticsearchConfiguration;
import org.graylog2.datatiering.DataTieringChecker;
import org.graylog2.datatiering.DataTieringConfig;
import org.graylog2.datatiering.DataTieringOrchestrator;
import org.graylog2.indexer.indexset.CustomFieldMapping;
import org.graylog2.indexer.indexset.CustomFieldMappings;
import org.graylog2.indexer.indexset.IndexSet;
import org.graylog2.indexer.indexset.IndexSetConfig;
import org.graylog2.indexer.indexset.profile.IndexFieldTypeProfile;
import org.graylog2.indexer.indexset.profile.IndexFieldTypeProfileService;
import org.graylog2.indexer.indexset.registry.IndexSetRegistry;
import org.graylog2.indexer.retention.strategies.NoopRetentionStrategy;
import org.graylog2.indexer.retention.strategies.NoopRetentionStrategyConfig;
import org.graylog2.indexer.rotation.strategies.MessageCountRotationStrategy;
import org.graylog2.indexer.rotation.strategies.MessageCountRotationStrategyConfig;
import org.graylog2.indexer.rotation.strategies.TimeBasedRotationStrategyConfig;
import org.graylog2.plugin.indexer.retention.RetentionStrategyConfig;
import org.joda.time.Duration;
import org.joda.time.Period;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.graylog2.indexer.indexset.IndexSetConfig.DEFAULT_INDEX_TEMPLATE_TYPE;
import static org.graylog2.indexer.template.EventIndexTemplateProvider.EVENT_TEMPLATE_TYPE;
import static org.graylog2.indexer.template.IndexTemplateProvider.ILLUMINATE_INDEX_TEMPLATE_TYPE;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IndexSetValidatorTest {

    @Mock
    private IndexSetRegistry indexSetRegistry;

    @Mock
    private ElasticsearchConfiguration elasticsearchConfiguration;

    @Mock
    private DataTieringOrchestrator dataTieringOrchestrator;

    @Mock
    private DataTieringChecker dataTieringChecker;

    @Mock
    private IndexFieldTypeProfileService profileService;

    private IndexSetValidator validator;

    @BeforeEach
    void setUp() {
        this.validator = createValidator();
    }

    @Test
    void validate() {
        final IndexSet indexSet = mock(IndexSet.class);
        when(indexSetRegistry.getAllIndexSets()).thenReturn(Collections.singleton(indexSet));
        when(indexSet.getIndexPrefix()).thenReturn("foo");
        IndexSetConfig validConfig = testIndexSetConfig();

        final Optional<IndexSetValidator.Violation> violation = validator.validate(validConfig);

        assertThat(violation).isNotPresent();
    }

    @Test
    void validateWhenAlreadyManaged() {
        final String prefix = "graylog_index";
        final IndexSetConfig newConfig = mock(IndexSetConfig.class);

        when(indexSetRegistry.isManagedIndex("graylog_index_0")).thenReturn(true);
        when(newConfig.indexPrefix()).thenReturn(prefix);

        final Optional<IndexSetValidator.Violation> violation = validator.validate(newConfig);

        assertThat(violation).isPresent();
    }

    @Test
    void validateWithConflict() {
        final IndexSetConfig newConfig = mock(IndexSetConfig.class);
        final IndexSet indexSet = mock(IndexSet.class);

        when(indexSetRegistry.getAllIndexSets()).thenReturn(Collections.singleton(indexSet));

        // New index prefix starts with existing index prefix
        when(indexSet.getIndexPrefix()).thenReturn("graylog");
        when(newConfig.indexPrefix()).thenReturn("graylog_index");

        final Optional<IndexSetValidator.Violation> violation = validator.validate(newConfig);

        assertThat(violation).isPresent();
    }

    @Test
    void validateWithConflict2() {
        final IndexSetConfig newConfig = mock(IndexSetConfig.class);
        final IndexSet indexSet = mock(IndexSet.class);

        when(indexSetRegistry.getAllIndexSets()).thenReturn(Collections.singleton(indexSet));

        // Existing index prefix starts with new index prefix
        when(indexSet.getIndexPrefix()).thenReturn("graylog");
        when(newConfig.indexPrefix()).thenReturn("gray");

        final Optional<IndexSetValidator.Violation> violation = validator.validate(newConfig);

        assertThat(violation).isPresent();
    }

    @Test
    void validateWithInvalidFieldTypeRefreshInterval() {
        final Duration fieldTypeRefreshInterval = Duration.millis(999);
        final IndexSetConfig newConfig = mock(IndexSetConfig.class);
        final IndexSet indexSet = mock(IndexSet.class);

        when(indexSetRegistry.getAllIndexSets()).thenReturn(Collections.singleton(indexSet));
        when(indexSet.getIndexPrefix()).thenReturn("foo");
        when(newConfig.indexPrefix()).thenReturn("graylog_index");
        when(newConfig.fieldLimit()).thenReturn(null);

        when(newConfig.fieldTypeRefreshInterval()).thenReturn(fieldTypeRefreshInterval);

        final Optional<IndexSetValidator.Violation> violation = validator.validate(newConfig);

        assertThat(violation).isPresent();
    }

    @Test
    void validateMaxRetentionPeriod() {
        when(indexSetRegistry.getAllIndexSets()).thenReturn(Set.of());

        // no max retention period configured
        assertThat(validator.validate(testIndexSetConfig())).isNotPresent();

        // max retention period >= effective retention period
        when(elasticsearchConfiguration.getMaxIndexRetentionPeriod()).thenReturn(Period.days(10));
        assertThat(validator.validate(testIndexSetConfig())).isNotPresent();

        // max retention period < effective retention period
        when(elasticsearchConfiguration.getMaxIndexRetentionPeriod()).thenReturn(Period.days(9));
        assertThat(validator.validate(testIndexSetConfig())).hasValueSatisfying(v ->
                assertThat(v.message()).contains("effective index retention period of P1W3D")
        );

        // rotation strategy is not time-based
        final IndexSetConfig modifiedConfig = testIndexSetConfig().toBuilder()
                .rotationStrategyConfig(MessageCountRotationStrategyConfig.create(Integer.MAX_VALUE))
                .rotationStrategyClass(MessageCountRotationStrategy.class.getCanonicalName())
                .build();
        assertThat(validator.validate(modifiedConfig)).isNotPresent();
    }

    @Test
    void validateIndexAction() {
        final String prefix = "graylog_index";
        final Duration fieldTypeRefreshInterval = Duration.standardSeconds(1L);
        final IndexSetConfig newConfig = mock(IndexSetConfig.class);
        final IndexSet indexSet = mock(IndexSet.class);
        final RetentionStrategyConfig retentionStrategyConfig = mock(RetentionStrategyConfig.class);

        when(indexSet.getIndexPrefix()).thenReturn("foo");
        when(indexSetRegistry.getAllIndexSets()).thenReturn(Collections.singleton(indexSet));
        when(newConfig.indexPrefix()).thenReturn(prefix);
        when(newConfig.fieldLimit()).thenReturn(null);
        when(newConfig.fieldTypeRefreshInterval()).thenReturn(fieldTypeRefreshInterval);
        when(newConfig.retentionStrategyConfig()).thenReturn(retentionStrategyConfig);

        final Optional<IndexSetValidator.Violation> violation = validator.validate(newConfig);

        assertThat(violation).isPresent();
    }

    @Test
    void testStrategiesPresentIfDataTiersIsNull() {
        final IndexSet indexSet = mock(IndexSet.class);
        when(indexSet.getIndexPrefix()).thenReturn("foo");
        when(indexSetRegistry.getAllIndexSets()).thenReturn(Collections.singleton(indexSet));


        assertThat(validator.validate(testIndexSetConfig().toBuilder().retentionStrategyConfig(null).build())).hasValueSatisfying(v ->
                assertThat(v.message()).contains("retention_strategy cannot be null")
        );
        assertThat(validator.validate(testIndexSetConfig().toBuilder().retentionStrategyClass(null).build())).hasValueSatisfying(v ->
                assertThat(v.message()).contains("retention_strategy_class cannot be null")
        );
        assertThat(validator.validate(testIndexSetConfig().toBuilder().rotationStrategyConfig(null).build())).hasValueSatisfying(v ->
                assertThat(v.message()).contains("rotation_strategy cannot be null")
        );
        assertThat(validator.validate(testIndexSetConfig().toBuilder().rotationStrategyClass(null).build())).hasValueSatisfying(v ->
                assertThat(v.message()).contains("rotation_strategy_class cannot be null")
        );
    }

    @Test
    void testDataTieringByDefaultDisabledInCloud() {
        final IndexSet indexSet = mock(IndexSet.class);
        when(indexSet.getIndexPrefix()).thenReturn("foo");
        when(indexSetRegistry.getAllIndexSets()).thenReturn(Collections.singleton(indexSet));

        this.validator = createValidator();

        IndexSetConfig config = testIndexSetConfig().toBuilder().dataTieringConfig(mock(DataTieringConfig.class)).build();
        assertThat(validator.validate(config)).hasValueSatisfying(v ->
                assertThat(v.message()).isEqualTo("data tiering feature is disabled!"));

        when(dataTieringChecker.isEnabled()).thenReturn(true);
        assertThat(validator.validate(config)).isEmpty();
    }

    @Test
    void testWarmTierKeywordReserved() {
        IndexSetConfig config = testIndexSetConfig().toBuilder().indexPrefix("warm_").build();

        this.validator = createValidator();

        assertThat(validator.validate(config)).hasValueSatisfying(v ->
                assertThat(v.message()).contains("contains reserved keyword 'warm_'!"));
    }

    @Test
    void testValidationOfProfilesInIndexSetConfig() {
        final IndexSet indexSet = mock(IndexSet.class);
        when(indexSetRegistry.getAllIndexSets()).thenReturn(Collections.singleton(indexSet));
        when(indexSet.getIndexPrefix()).thenReturn("foo");

        this.validator = createValidator();
        IndexSetConfig config = testIndexSetConfig().toBuilder().indexTemplateType(EVENT_TEMPLATE_TYPE).fieldTypeProfile("smth").build();
        assertThat(validator.validate(config)).hasValueSatisfying(v ->
                assertThat(v.message()).isEqualTo("Profiles cannot be set for index sets of type events"));

        config = testIndexSetConfig().toBuilder().indexTemplateType("failures").fieldTypeProfile("smth").build();
        assertThat(validator.validate(config)).hasValueSatisfying(v ->
                assertThat(v.message()).isEqualTo("Profiles cannot be set for index sets of type failures"));

        config = testIndexSetConfig().toBuilder().indexTemplateType(ILLUMINATE_INDEX_TEMPLATE_TYPE).fieldTypeProfile("smth").build();
        assertThat(validator.validate(config)).hasValueSatisfying(v ->
                assertThat(v.message()).isEqualTo("Profiles cannot be set for index sets of type illuminate_content"));

        config = testIndexSetConfig().toBuilder().indexTemplateType(EVENT_TEMPLATE_TYPE).fieldTypeProfile("").build();
        assertThat(validator.validate(config)).isEmpty();
        config = testIndexSetConfig().toBuilder().indexTemplateType(EVENT_TEMPLATE_TYPE).fieldTypeProfile(null).build();
        assertThat(validator.validate(config)).isEmpty();
        config = testIndexSetConfig().toBuilder().indexTemplateType("failures").fieldTypeProfile("").build();
        assertThat(validator.validate(config)).isEmpty();
        config = testIndexSetConfig().toBuilder().indexTemplateType("failures").fieldTypeProfile(null).build();
        assertThat(validator.validate(config)).isEmpty();

        config = testIndexSetConfig().toBuilder().indexTemplateType(DEFAULT_INDEX_TEMPLATE_TYPE).fieldTypeProfile("smth").build();
        assertThat(validator.validate(config)).isEmpty();
    }

    @Test
    void testValidationOfCustomMappingsInIndexSetConfig() {
        final IndexSet indexSet = mock(IndexSet.class);
        when(indexSetRegistry.getAllIndexSets()).thenReturn(Collections.singleton(indexSet));
        when(indexSet.getIndexPrefix()).thenReturn("foo");

        this.validator = createValidator();
        IndexSetConfig config = testIndexSetConfig().toBuilder().indexTemplateType(EVENT_TEMPLATE_TYPE)
                .customFieldMappings(new CustomFieldMappings(List.of(new CustomFieldMapping("john", "long"))))
                .build();
        assertThat(validator.validate(config)).hasValueSatisfying(v ->
                assertThat(v.message()).isEqualTo("Custom field mappings cannot be set for index sets of type events"));

        config = testIndexSetConfig().toBuilder().indexTemplateType("failures")
                .customFieldMappings(new CustomFieldMappings(List.of(new CustomFieldMapping("john", "long"))))
                .build();
        assertThat(validator.validate(config)).hasValueSatisfying(v ->
                assertThat(v.message()).isEqualTo("Custom field mappings cannot be set for index sets of type failures"));

        config = testIndexSetConfig().toBuilder().indexTemplateType(ILLUMINATE_INDEX_TEMPLATE_TYPE)
                .customFieldMappings(new CustomFieldMappings(List.of(new CustomFieldMapping("john", "long"))))
                .build();
        assertThat(validator.validate(config)).hasValueSatisfying(v ->
                assertThat(v.message()).isEqualTo("Custom field mappings cannot be set for index sets of type illuminate_content"));

        config = testIndexSetConfig().toBuilder().indexTemplateType(EVENT_TEMPLATE_TYPE)
                .customFieldMappings(new CustomFieldMappings())
                .build();
        assertThat(validator.validate(config)).isEmpty();
        config = testIndexSetConfig().toBuilder().indexTemplateType("failures")
                .customFieldMappings(new CustomFieldMappings())
                .build();
        assertThat(validator.validate(config)).isEmpty();

        config = testIndexSetConfig().toBuilder().indexTemplateType(DEFAULT_INDEX_TEMPLATE_TYPE)
                .customFieldMappings(new CustomFieldMappings(List.of(new CustomFieldMapping("john", "long"))))
                .build();
        assertThat(validator.validate(config)).isEmpty();
    }

    @Test
    void testValidationOfFieldLimitInIndexSetConfig() {
        final IndexSet indexSet = mock(IndexSet.class);
        when(indexSetRegistry.getAllIndexSets()).thenReturn(Collections.singleton(indexSet));
        when(indexSet.getIndexPrefix()).thenReturn("foo");

        this.validator = createValidator();
        IndexSetConfig config = testIndexSetConfig().toBuilder().indexTemplateType(EVENT_TEMPLATE_TYPE).fieldLimit(1500).build();
        assertThat(validator.validate(config)).hasValueSatisfying(v ->
                assertThat(v.message()).contains("A field limit can only be set for message index sets"));

        // A type whose template ignores the field limit.
        config = testIndexSetConfig().toBuilder().indexTemplateType("asset-history").fieldLimit(1500).build();
        assertThat(validator.validate(config)).isPresent();

        // Old index sets have no template type stored.
        config = testIndexSetConfig().toBuilder().indexTemplateType(null).fieldLimit(1500).build();
        assertThat(validator.validate(config)).isEmpty();

        config = testIndexSetConfig().toBuilder().indexTemplateType(EVENT_TEMPLATE_TYPE).fieldLimit(null).build();
        assertThat(validator.validate(config)).isEmpty();

        config = testIndexSetConfig().toBuilder().indexTemplateType(DEFAULT_INDEX_TEMPLATE_TYPE).fieldLimit(1500).build();
        assertThat(validator.validate(config)).isEmpty();

        config = testIndexSetConfig().toBuilder().indexTemplateType(ILLUMINATE_INDEX_TEMPLATE_TYPE).fieldLimit(1500).build();
        assertThat(validator.validate(config)).isEmpty();
    }

    @Test
    void testValidationOfProfileSizeAgainstFieldLimit() {
        final IndexSet indexSet = mock(IndexSet.class);
        when(indexSetRegistry.getAllIndexSets()).thenReturn(Collections.singleton(indexSet));
        when(indexSet.getIndexPrefix()).thenReturn("foo");

        final String profileId = "profile-id";
        when(profileService.get(profileId)).thenReturn(Optional.of(profileWithMappings(profileId, 8)));

        final IndexSetConfig config = testIndexSetConfig().toBuilder()
                .fieldLimit(20)
                .fieldTypeProfile(profileId)
                .build();

        assertThat(validator.validate(config)).hasValueSatisfying(v ->
                assertThat(v.message()).contains("8 mappings", "field limit of 20"));
    }

    @Test
    void testValidationOfMergedProfileAndCustomMappingsAgainstFieldLimit() {
        final IndexSet indexSet = mock(IndexSet.class);
        when(indexSetRegistry.getAllIndexSets()).thenReturn(Collections.singleton(indexSet));
        when(indexSet.getIndexPrefix()).thenReturn("foo");

        final String profileId = "profile-id";
        when(profileService.get(profileId)).thenReturn(Optional.of(profileWithMappings(profileId, 7)));

        final IndexSetConfig fittingConfig = testIndexSetConfig().toBuilder()
                .fieldLimit(20)
                .fieldTypeProfile(profileId)
                .build();
        assertThat(validator.validate(fittingConfig)).isEmpty();

        final IndexSetConfig overflowingConfig = fittingConfig.toBuilder()
                .customFieldMappings(new CustomFieldMappings(List.of(new CustomFieldMapping("custom_field", "long"))))
                .build();
        assertThat(validator.validate(overflowingConfig)).hasValueSatisfying(v ->
                assertThat(v.message()).contains("7 mappings", "field limit of 20"));
    }

    @Test
    void testValidationOfDynamicMappingDisabledInIndexSetConfig() {
        final IndexSet indexSet = mock(IndexSet.class);
        when(indexSetRegistry.getAllIndexSets()).thenReturn(Collections.singleton(indexSet));
        when(indexSet.getIndexPrefix()).thenReturn("foo");

        this.validator = createValidator();
        IndexSetConfig config = testIndexSetConfig().toBuilder().indexTemplateType(EVENT_TEMPLATE_TYPE).dynamicMappingDisabled(true).build();
        assertThat(validator.validate(config)).hasValueSatisfying(v ->
                assertThat(v.message()).contains("Dynamic mapping can only be disabled for message index sets"));

        config = testIndexSetConfig().toBuilder().indexTemplateType(EVENT_TEMPLATE_TYPE).dynamicMappingDisabled(false).build();
        assertThat(validator.validate(config)).isEmpty();

        when(profileService.get("smth")).thenReturn(Optional.of(new IndexFieldTypeProfile(null, "profile", null, new CustomFieldMappings())));
        config = testIndexSetConfig().toBuilder().indexTemplateType(DEFAULT_INDEX_TEMPLATE_TYPE).dynamicMappingDisabled(true).fieldTypeProfile("smth").build();
        assertThat(validator.validate(config)).isEmpty();
    }

    @Test
    void testDynamicMappingCanOnlyBeDisabledWithProfile() {
        final IndexSet indexSet = mock(IndexSet.class);
        when(indexSetRegistry.getAllIndexSets()).thenReturn(Collections.singleton(indexSet));
        when(indexSet.getIndexPrefix()).thenReturn("foo");

        this.validator = createValidator();
        IndexSetConfig config = testIndexSetConfig().toBuilder().indexTemplateType(DEFAULT_INDEX_TEMPLATE_TYPE).dynamicMappingDisabled(true).fieldTypeProfile(null).build();
        assertThat(validator.validate(config)).hasValueSatisfying(v ->
                assertThat(v.message()).contains("Dynamic mapping can only be disabled for index sets with a field type profile"));

        config = testIndexSetConfig().toBuilder().indexTemplateType(DEFAULT_INDEX_TEMPLATE_TYPE).dynamicMappingDisabled(true).fieldTypeProfile("").build();
        assertThat(validator.validate(config)).hasValueSatisfying(v ->
                assertThat(v.message()).contains("Dynamic mapping can only be disabled for index sets with a field type profile"));

        config = testIndexSetConfig().toBuilder().indexTemplateType(DEFAULT_INDEX_TEMPLATE_TYPE).dynamicMappingDisabled(true).fieldTypeProfile("missing").build();
        assertThat(validator.validate(config)).hasValueSatisfying(v ->
                assertThat(v.message()).contains("<missing> does not exist"));

        // Illuminate index sets can't have a profile; their fixed field types count as one.
        config = testIndexSetConfig().toBuilder().indexTemplateType(ILLUMINATE_INDEX_TEMPLATE_TYPE).dynamicMappingDisabled(true).build();
        assertThat(validator.validate(config)).isEmpty();

        config = testIndexSetConfig().toBuilder().indexTemplateType(DEFAULT_INDEX_TEMPLATE_TYPE).dynamicMappingDisabled(false).fieldTypeProfile(null).build();
        assertThat(validator.validate(config)).isEmpty();
    }

    private IndexSetValidator createValidator() {
        return new IndexSetValidator(indexSetRegistry,
                elasticsearchConfiguration,
                dataTieringOrchestrator,
                dataTieringChecker,
                Set.of(),
                profileService,
                new IndexSetFieldLimitValidator(profileService));
    }

    private static IndexFieldTypeProfile profileWithMappings(String profileId, int mappingCount) {
        return new IndexFieldTypeProfile(
                profileId,
                "profile",
                "profile",
                new CustomFieldMappings(IntStream.range(0, mappingCount)
                        .mapToObj(i -> new CustomFieldMapping("profile_field_" + i, "long"))
                        .toList()));
    }

    private IndexSetConfig testIndexSetConfig() {
        return IndexSetConfig.builder()
                .isWritable(true)
                .title("Test 1")
                .description("A test index-set.")
                .indexPrefix("graylog1")
                .indexWildcard("graylog1_*")
                .rotationStrategyConfig(TimeBasedRotationStrategyConfig.builder().maxRotationPeriod(Period.days(1)).build())
                .rotationStrategyClass(TimeBasedRotationStrategyConfig.class.getCanonicalName())
                .retentionStrategyConfig(NoopRetentionStrategyConfig.create(10))
                .retentionStrategyClass(NoopRetentionStrategy.class.getCanonicalName())
                .shards(4)
                .replicas(0)
                .creationDate(ZonedDateTime.now(ZoneOffset.UTC))
                .indexTemplateName("graylog1-template")
                .indexAnalyzer("standard")
                .indexOptimizationMaxNumSegments(1)
                .indexOptimizationDisabled(false)
                .build();
    }
}
