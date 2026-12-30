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
package org.graylog2.indexer.fieldtypes.mapping;

import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotFoundException;
import org.graylog2.indexer.indexset.CustomFieldMapping;
import org.graylog2.indexer.indexset.CustomFieldMappings;
import org.graylog2.indexer.indexset.IndexSet;
import org.graylog2.indexer.indexset.IndexSetConfig;
import org.graylog2.indexer.indexset.IndexSetService;
import org.graylog2.indexer.indexset.MongoIndexSet;
import org.graylog2.indexer.indexset.profile.IndexFieldTypeProfile;
import org.graylog2.indexer.indexset.profile.IndexFieldTypeProfileService;
import org.graylog2.indexer.indexset.validation.IndexSetFieldLimitValidator;
import org.graylog2.rest.bulk.model.BulkOperationFailure;
import org.graylog2.rest.bulk.model.BulkOperationResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static org.graylog2.shared.utilities.StringUtils.f;

public class FieldTypeMappingsService {

    private static final Logger LOG = LoggerFactory.getLogger(FieldTypeMappingsService.class);

    private final IndexSetService indexSetService;
    private final MongoIndexSet.Factory mongoIndexSetFactory;
    private final CustomMappingValidation customMappingValidation;
    private final IndexSetFieldLimitValidator fieldLimitValidator;

    private final IndexFieldTypeProfileService profileService;

    @Inject
    public FieldTypeMappingsService(final IndexSetService indexSetService,
                                    final MongoIndexSet.Factory mongoIndexSetFactory,
                                    final IndexFieldTypeProfileService profileService,
                                    final CustomMappingValidation customMappingValidation,
                                    final IndexSetFieldLimitValidator fieldLimitValidator) {
        this.indexSetService = indexSetService;
        this.mongoIndexSetFactory = mongoIndexSetFactory;
        this.profileService = profileService;
        this.customMappingValidation = customMappingValidation;
        this.fieldLimitValidator = fieldLimitValidator;
    }

    public void changeFieldType(final CustomFieldMapping customMapping,
                                final Set<String> indexSetsIds,
                                final boolean rotateImmediately) {
        customMappingValidation.checkFieldTypeCanBeChanged(customMapping.fieldName());
        customMappingValidation.checkType(customMapping);
        checkAllIndicesSupportFieldTypeChange(customMapping.fieldName(), indexSetsIds);

        final Set<String> indexSetIdsWithError = new HashSet<>();

        for (String indexSetId : indexSetsIds) {
                indexSetService.get(indexSetId).ifPresent(indexSetConfig -> {
                    final var rollbackMappings = new CustomFieldMappings(indexSetConfig.customFieldMappings());
                    try {
                        var updatedIndexSetConfig = storeMapping(customMapping, indexSetConfig);
                        if (rotateImmediately) {
                            updatedIndexSetConfig.ifPresent(this::cycleIndexSet);
                        }
                    } catch (Exception ex) {
                        LOG.error("Failed to update field type in index set: " + indexSetId, ex);
                        indexSetIdsWithError.add(indexSetId);
                        try {
                            // rolling back changes in MongoDB
                            indexSetService.save(
                                    indexSetConfig.toBuilder()
                                            .customFieldMappings(rollbackMappings)
                                            .build()
                            );
                        } catch (Exception e) {
                            LOG.error("Failed to roll back field types for index set: " + indexSetId, e);
                        }
                    }
                });
        }
        if(!indexSetIdsWithError.isEmpty()) {
            throw new RuntimeException("Failed to update field types in index set(s): " + String.join(",", indexSetIdsWithError) + ". Please check logs for details.");
        }
    }

    public void setProfile(final Set<String> indexSetsIds,
                           final String profileId,
                           final boolean rotateImmediately) {
        checkProfile(profileId);
        checkAllIndicesSupportProfileChange(indexSetsIds);

        for (String indexSetId : indexSetsIds) {
            try {
                indexSetService.get(indexSetId).ifPresent(indexSetConfig -> {
                    var updatedIndexSetConfig = setProfileForIndexSet(profileId, indexSetConfig);
                    if (rotateImmediately) {
                        updatedIndexSetConfig.ifPresent(this::cycleIndexSet);
                    }
                });
            } catch (Exception ex) {
                LOG.error("Failed to update field type in index set : " + indexSetId, ex);
                throw ex;
            }
        }
    }

    public void removeProfileFromIndexSets(final Set<String> indexSetsIds,
                                           final boolean rotateImmediately) {
        final List<IndexSetConfig> indexSetConfigs = indexSetService.findByIds(indexSetsIds);
        checkNoIndexSetNeedsProfileForDisabledDynamicMapping(indexSetConfigs);
        for (IndexSetConfig indexSetConfig : indexSetConfigs) {
            try {
                var updatedIndexSetConfig = removeProfileFromIndexSet(indexSetConfig);
                if (rotateImmediately) {
                    updatedIndexSetConfig.ifPresent(this::cycleIndexSet);
                }
            } catch (Exception ex) {
                LOG.error("Failed to update field type in index set : " + indexSetConfig.id(), ex);
                throw ex;
            }
        }
    }

    public Map<String, BulkOperationResponse> bulkSetProfile(final Set<String> indexSetsIds,
                                                             final String profileId,
                                                             final boolean rotateImmediately) {
        checkProfile(profileId);
        return changeProfileOfEach(indexSetsIds, rotateImmediately, IndexSetConfig::canHaveProfile,
                indexSetConfig -> setProfileForIndexSet(profileId, indexSetConfig));
    }

    public Map<String, BulkOperationResponse> bulkRemoveProfile(final Set<String> indexSetsIds,
                                                                final boolean rotateImmediately) {
        return changeProfileOfEach(indexSetsIds, rotateImmediately, indexSetConfig -> true, this::removeProfileFromIndexSet);
    }

    /**
     * Changes each index set independently. A change that was stored but whose rotation failed is reported
     * as a success with an error and is never rolled back.
     */
    private Map<String, BulkOperationResponse> changeProfileOfEach(final Set<String> indexSetsIds,
                                                                   final boolean rotateImmediately,
                                                                   final Predicate<IndexSetConfig> eligible,
                                                                   final Function<IndexSetConfig, Optional<IndexSetConfig>> change) {
        return indexSetsIds.stream().collect(Collectors.toMap(Function.identity(),
                indexSetId -> changeProfile(indexSetId, rotateImmediately, eligible, change)));
    }

    private BulkOperationResponse changeProfile(final String indexSetId,
                                                final boolean rotateImmediately,
                                                final Predicate<IndexSetConfig> eligible,
                                                final Function<IndexSetConfig, Optional<IndexSetConfig>> change) {
        final Optional<IndexSetConfig> updatedIndexSetConfig;
        try {
            final Optional<IndexSetConfig> indexSetConfig = indexSetService.get(indexSetId);
            if (indexSetConfig.isEmpty()) {
                return failure(indexSetId, "Index set not found");
            }
            if (!eligible.test(indexSetConfig.get())) {
                return failure(indexSetId, "Index set " + indexSetConfig.get().title() + " cannot have a field type profile");
            }
            updatedIndexSetConfig = change.apply(indexSetConfig.get());
        } catch (Exception ex) {
            LOG.error("Failed to change field type profile of index set: " + indexSetId, ex);
            return failure(indexSetId, ex.getMessage());
        }
        if (rotateImmediately) {
            try {
                updatedIndexSetConfig.ifPresent(this::cycleIndexSet);
            } catch (Exception ex) {
                LOG.error("Failed to rotate index set after changing its field type profile: " + indexSetId, ex);
                return new BulkOperationResponse(1, List.of(), List.of("Profile change applied, but rotation failed: " + ex.getMessage()));
            }
        }
        return new BulkOperationResponse(1, List.of());
    }

    private static BulkOperationResponse failure(final String indexSetId, final String explanation) {
        return new BulkOperationResponse(0, List.of(new BulkOperationFailure(indexSetId, explanation)));
    }

    public Map<String, BulkOperationResponse> removeCustomMappingForFields(final List<String> fieldNames,
                                                                           final Set<String> indexSetsIds,
                                                                           final boolean rotateImmediately) {
        Map<String, BulkOperationResponse> result = new HashMap<>();
        for (String indexSetId : indexSetsIds) {
            try {
                indexSetService.get(indexSetId).ifPresentOrElse(
                        indexSetConfig -> result.put(indexSetId, removeMappings(fieldNames, indexSetConfig, rotateImmediately)),
                        () -> result.put(indexSetId, new BulkOperationResponse(List.of("Index set with following ID not present in the database: " + indexSetId)))
                );
            } catch (Exception ex) {
                LOG.error("Failed to remove custom mappings for fields " + fieldNames.toString() + " in index set : " + indexSetId, ex);
                result.put(indexSetId, new BulkOperationResponse(List.of("Exception while removing custom field mappings for index set : " + indexSetId + ": " + ex.getMessage())));
            }
        }
        return result;
    }

    private BulkOperationResponse removeMappings(final List<String> fieldNames,
                                                 final IndexSetConfig indexSetConfig,
                                                 final boolean rotateImmediately) {
        final CustomFieldMappings previousCustomFieldMappings = indexSetConfig.customFieldMappings();
        final Set<String> fieldsWithoutCustomMappings = fieldNames.stream()
                .filter(fieldName -> !previousCustomFieldMappings.containsCustomMappingForField(fieldName))
                .collect(Collectors.toSet());
        final boolean removedSmth = previousCustomFieldMappings.removeIf(customFieldMapping -> fieldNames.stream().anyMatch(fieldName -> customFieldMapping.fieldName().equals(fieldName)));
        final int fieldsRemoved = fieldNames.size() - fieldsWithoutCustomMappings.size();
        final List<BulkOperationFailure> failures = fieldsWithoutCustomMappings.stream()
                .map(f -> new BulkOperationFailure(f, "Field not present in custom mappings"))
                .collect(Collectors.toCollection(ArrayList::new));
        final List<String> errors = new LinkedList<>();
        if (removedSmth) {
            var updatedIndexSetConfig = Optional.of(indexSetService.save(
                    indexSetConfig.toBuilder()
                            .customFieldMappings(previousCustomFieldMappings)
                            .build()
            ));

            if (rotateImmediately) {
                try {
                    updatedIndexSetConfig.ifPresent(this::cycleIndexSet);
                } catch (Exception ex) {
                    errors.add("Failed to rotate index set after successful custom mapping removal: " + ex.getMessage());
                    LOG.error("Failed to rotate index set after successful custom mapping removal for fields " + fieldNames.toString() + " in index set : " + indexSetConfig.id(), ex);
                }
            }

        }
        return new BulkOperationResponse(fieldsRemoved,
                failures,
                errors);
    }

    private Optional<IndexSetConfig> storeMapping(final CustomFieldMapping customMapping,
                                                  final IndexSetConfig indexSetConfig) {
        final CustomFieldMappings previousCustomFieldMappings = indexSetConfig.customFieldMappings();
        if (previousCustomFieldMappings.contains(customMapping)) {
            return Optional.empty();
        }
        final IndexSetConfig updatedConfig = indexSetConfig.toBuilder()
                .customFieldMappings(previousCustomFieldMappings.mergeWith(customMapping))
                .build();
        checkFieldLimit(updatedConfig);
        return Optional.of(indexSetService.save(updatedConfig));
    }

    private Optional<IndexSetConfig> setProfileForIndexSet(final String profileId,
                                                           final IndexSetConfig indexSetConfig) {
        if (Objects.equals(indexSetConfig.fieldTypeProfile(), profileId)) {
            return Optional.empty();
        }
        final IndexSetConfig updatedConfig = indexSetConfig.toBuilder()
                .fieldTypeProfile(profileId)
                .build();
        checkFieldLimit(updatedConfig);
        return Optional.of(indexSetService.save(updatedConfig));
    }

    private void checkFieldLimit(final IndexSetConfig indexSetConfig) {
        fieldLimitValidator.validate(indexSetConfig).ifPresent(message -> {
            throw new BadRequestException(message);
        });
    }

    private Optional<IndexSetConfig> removeProfileFromIndexSet(final IndexSetConfig indexSetConfig) {
        if (indexSetConfig.fieldTypeProfile() == null) {
            return Optional.empty();
        }
        if (needsProfileForDisabledDynamicMapping(indexSetConfig)) {
            throw new BadRequestException(profileNeededMessage(List.of(indexSetConfig)));
        }
        return Optional.of(indexSetService.save(
                indexSetConfig.toBuilder()
                        .fieldTypeProfile(null)
                        .build()
        ));
    }

    void cycleIndexSet(final IndexSetConfig indexSetConfig) {
        final IndexSet mongoIndexSet = mongoIndexSetFactory.create(indexSetConfig);
        mongoIndexSet.cycle();
    }

    private void checkProfile(final String profileId) {
        final Optional<IndexFieldTypeProfile> fieldTypeProfile = profileService.get(profileId);
        if (fieldTypeProfile.isPresent()) {
            customMappingValidation.checkProfile(fieldTypeProfile.get());
        } else {
            throw new NotFoundException("No profile with id : " + profileId);
        }
    }

    private void checkAllIndicesSupportFieldTypeChange(final String fieldName, final Set<String> indexSetsIds) {
        final List<IndexSetConfig> indexSetConfigs = filterOutIndicesThatCannotHaveFieldTypeChanged(indexSetsIds);
        if (!indexSetConfigs.isEmpty()) {
            throw new BadRequestException("Unable to change field type of " + fieldName + ", not allowed to change type in indices : " + indexSetConfigs.stream().map(IndexSetConfig::title).toList());
        }
    }

    private void checkAllIndicesSupportProfileChange(final Set<String> indexSetsIds) {
        final List<IndexSetConfig> indexSetConfigs = filterOutIndicesThatCannotHaveProfileSet(indexSetsIds);
        if (!indexSetConfigs.isEmpty()) {
            throw new BadRequestException("Unable to change profile in indices : " + indexSetConfigs.stream().map(IndexSetConfig::title).toList());
        }
    }

    private void checkNoIndexSetNeedsProfileForDisabledDynamicMapping(final List<IndexSetConfig> indexSetConfigs) {
        final List<IndexSetConfig> needingProfile = indexSetConfigs.stream()
                .filter(FieldTypeMappingsService::needsProfileForDisabledDynamicMapping)
                .toList();
        if (!needingProfile.isEmpty()) {
            throw new BadRequestException(profileNeededMessage(needingProfile));
        }
    }

    private static boolean needsProfileForDisabledDynamicMapping(final IndexSetConfig indexSetConfig) {
        return indexSetConfig.fieldTypeProfile() != null && Boolean.TRUE.equals(indexSetConfig.dynamicMappingDisabled());
    }

    private static String profileNeededMessage(final List<IndexSetConfig> indexSetConfigs) {
        return f("Unable to remove the profile, dynamic mapping is disabled in index sets: %s", indexSetConfigs.stream().map(IndexSetConfig::title).collect(Collectors.joining(", ")));
    }

    private List<IndexSetConfig> filterOutIndicesThatCannotHaveFieldTypeChanged(final Set<String> indexSetsIds) {
        return indexSetsIds.stream()
                .map(indexSetService::get)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .filter(index -> !index.canHaveCustomFieldMappings())
                .toList();
    }

    private List<IndexSetConfig> filterOutIndicesThatCannotHaveProfileSet(final Set<String> indexSetsIds) {
        return indexSetsIds.stream()
                .map(indexSetService::get)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .filter(index -> !index.canHaveProfile())
                .toList();
    }
}
