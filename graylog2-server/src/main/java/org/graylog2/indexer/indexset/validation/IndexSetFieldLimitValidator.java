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

import com.google.common.base.Strings;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.graylog2.indexer.indexset.CustomFieldMappings;
import org.graylog2.indexer.indexset.IndexSetConfig;
import org.graylog2.indexer.indexset.profile.IndexFieldTypeProfile;
import org.graylog2.indexer.indexset.profile.IndexFieldTypeProfileService;
import org.graylog2.indexer.template.IndexMappingFieldCount;

import java.util.Optional;

import static org.graylog2.indexer.indexset.fields.FieldLimitField.DEFAULT_FIELD_LIMIT;
import static org.graylog2.shared.utilities.StringUtils.f;

@Singleton
public class IndexSetFieldLimitValidator {
    private final IndexFieldTypeProfileService profileService;

    @Inject
    public IndexSetFieldLimitValidator(final IndexFieldTypeProfileService profileService) {
        this.profileService = profileService;
    }

    public Optional<String> validate(final IndexSetConfig config) {
        if (!config.canHaveFieldLimitAndDynamicMapping()) {
            return Optional.empty();
        }

        final Optional<IndexFieldTypeProfile> profile = Optional.ofNullable(config.fieldTypeProfile())
                .filter(profileId -> !Strings.isNullOrEmpty(profileId))
                .flatMap(profileService::get);
        final CustomFieldMappings customFieldMappings = profile
                .map(p -> p.customFieldMappings().mergeWith(config.customFieldMappings()))
                .orElse(config.customFieldMappings());

        if (customFieldMappings == null || customFieldMappings.isEmpty()) {
            return Optional.empty();
        }

        final int fieldLimit = Optional.ofNullable(config.fieldLimit()).orElse(DEFAULT_FIELD_LIMIT);
        final boolean dynamicMappingDisabled = Boolean.TRUE.equals(config.dynamicMappingDisabled());
        final int mappedFieldCount = IndexMappingFieldCount.count(customFieldMappings, dynamicMappingDisabled);
        if (mappedFieldCount <= fieldLimit) {
            return Optional.empty();
        }

        return Optional.of(errorMessage(config, profile, mappedFieldCount, fieldLimit));
    }

    private static String errorMessage(final IndexSetConfig config,
                                       final Optional<IndexFieldTypeProfile> profile,
                                       final int mappedFieldCount,
                                       final int fieldLimit) {
        if (profile.isPresent()) {
            return f("The field type profile <%s> has %d mappings. Together with the index set's custom field mappings and Graylog's internal fields, it would create %d mapped fields, exceeding the field limit of %d. Reduce the number of mappings or raise the field limit.",
                    profile.get().name(), profile.get().customFieldMappings().size(), mappedFieldCount, fieldLimit);
        }
        return f("The custom field mappings of index set <%s> and Graylog's internal fields would create %d mapped fields, exceeding the field limit of %d. Reduce the number of mappings or raise the field limit.",
                config.title(), mappedFieldCount, fieldLimit);
    }
}
