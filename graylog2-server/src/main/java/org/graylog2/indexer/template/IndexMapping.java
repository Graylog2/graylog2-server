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
package org.graylog2.indexer.template;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import org.graylog2.indexer.indexset.CustomFieldMappings;
import org.graylog2.indexer.indexset.IndexSetMappingTemplate;
import org.graylog2.indexer.indices.Template;
import org.graylog2.plugin.Message;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;

import static org.graylog2.plugin.Message.FIELDS_UNCHANGEABLE_BY_CUSTOM_MAPPINGS;

/**
 * Representing the message type mapping in Elasticsearch. This is giving ES more
 * information about what the fields look like and how it should analyze them.
 */
public abstract class IndexMapping extends AbstractMapping {
    public static final String TYPE_MESSAGE = "message";
    public static final String PROPERTIES = "properties";
    public static final String DYNAMIC_TEMPLATES = "dynamic_templates";
    public static final String SOURCE = "_source";
    public static final String DYNAMIC = "dynamic";

    @Override
    public Template toTemplate(final IndexSetMappingTemplate indexSetConfig,
                               final Long order) {
        return messageTemplate(indexSetConfig.indexWildcard(),
                indexSetConfig.indexAnalyzer(),
                order,
                indexSetConfig.customFieldMappings(),
                indexSetConfig.fieldLimit(),
                Boolean.TRUE.equals(indexSetConfig.dynamicMappingDisabled()));
    }

    protected Map<String, Object> analyzerKeyword() {
        return ImmutableMap.of("analyzer_keyword", ImmutableMap.of(
                "tokenizer", "keyword",
                "filter", "lowercase"));
    }

    public Template messageTemplate(final String indexPattern,
                                    final String analyzer,
                                    final Long order,
                                    final CustomFieldMappings customFieldMappings,
                                    @Nullable final Integer fieldLimit,
                                    final boolean dynamicMappingDisabled) {
        final var indexSettings = ImmutableMap.<String, Object>builder().put("analysis", analysisSettings());
        if (fieldLimit != null) {
            indexSettings.put("mapping", Map.of("total_fields", Map.of("limit", fieldLimit)));
        }
        var settings = new Template.Settings(Map.of("index", indexSettings.build()));
        var mappings = mapping(analyzer, customFieldMappings, dynamicMappingDisabled);

        return createTemplate(indexPattern, order, settings, mappings);
    }

    public Map<String, Object> analysisSettings() {
        return Map.of("analyzer", analyzerKeyword());
    }

    Template createTemplate(String indexPattern, Long order, Template.Settings settings, Template.Mappings mappings) {
        return Template.create(indexPattern, mappings, order, settings);
    }

    protected Template.Mappings mapping(final String analyzer,
                                        final CustomFieldMappings customFieldMappings,
                                        final boolean dynamicMappingDisabled) {
        return new Template.Mappings(ImmutableMap.of(TYPE_MESSAGE, messageMapping(analyzer, customFieldMappings, dynamicMappingDisabled)));
    }

    protected Map<String, Object> messageMapping(final String analyzer,
                                                 final CustomFieldMappings customFieldMappings) {
        return messageMapping(analyzer, customFieldMappings, false);
    }

    protected Map<String, Object> messageMapping(final String analyzer,
                                                 final CustomFieldMappings customFieldMappings,
                                                 final boolean dynamicMappingDisabled) {
        if (!dynamicMappingDisabled) {
            return ImmutableMap.of(
                    PROPERTIES, fieldProperties(analyzer, customFieldMappings),
                    DYNAMIC_TEMPLATES, dynamicTemplate(),
                    SOURCE, enabled());
        }
        // The search backend ignores dynamic templates when dynamic mapping is off, so the internal fields
        // they would map need explicit mappings to stay searchable.
        return ImmutableMap.of(
                PROPERTIES, ImmutableMap.<String, Map<String, Object>>builder()
                        .putAll(fieldProperties(analyzer, customFieldMappings))
                        .putAll(internalFieldProperties())
                        .build(),
                DYNAMIC, false,
                SOURCE, enabled());
    }

    /**
     * Mappings for all of Graylog's own {@code gl2_*} fields, for other templates that turn off dynamic mapping.
     */
    public Map<String, Map<String, Object>> gl2FieldProperties() {
        return ImmutableMap.<String, Map<String, Object>>builder()
                .putAll(gl2ProcessingFields())
                .putAll(internalFieldProperties())
                .build();
    }

    private Map<String, Map<String, Object>> internalFieldProperties() {
        return ImmutableMap.<String, Map<String, Object>>builder()
                .put(Message.FIELD_GL2_PROCESSING_ERROR, notAnalyzedString())
                .put(Message.FIELD_GL2_REMOTE_HOSTNAME, notAnalyzedString())
                .put(Message.FIELD_GL2_REMOTE_IP, notAnalyzedString())
                .put(Message.FIELD_GL2_REMOTE_PORT, typeLong())
                .put(Message.FIELD_GL2_SOURCE_COLLECTOR, notAnalyzedString())
                .put(Message.FIELD_GL2_SOURCE_INPUT, notAnalyzedString())
                .put(Message.FIELD_GL2_SOURCE_NODE, notAnalyzedString())
                .put(Message.FIELD_GL2_FORWARDER_INPUT, notAnalyzedString())
                .put(Message.FIELD_GL2_SOURCE_CLUSTER_ID, notAnalyzedString())
                .put(Message.FIELD_GL2_SOURCE_NODE_ID, notAnalyzedString())
                .build();
    }

    private Map<String, Map<String, Object>> internalFieldsMapping() {
        return ImmutableMap.of("internal_fields",
                ImmutableMap.of(
                        "match", "gl2_*",
                        "match_mapping_type", "string",
                        "mapping", notAnalyzedString())
        );
    }

    protected List<Map<String, Map<String, Object>>> dynamicTemplate() {
        final Map<String, Map<String, Object>> templateInternal = internalFieldsMapping();

        final Map<String, Map<String, Object>> templateAll = ImmutableMap.of("store_generic", dynamicStrings());

        return ImmutableList.of(templateInternal, templateAll);
    }

    abstract Map<String, Object> dynamicStrings();

    protected Map<String, Map<String, Object>> fieldProperties(final String analyzer,
                                                               final CustomFieldMappings customFieldMappings) {
        final ImmutableMap.Builder<String, Map<String, Object>> builder = ImmutableMap.<String, Map<String, Object>>builder()
                .put(Message.FIELD_MESSAGE, analyzedString(analyzer, false))
                // http://joda-time.sourceforge.net/api-release/org/joda/time/format/DateTimeFormat.html
                // http://www.elasticsearch.org/guide/reference/mapping/date-format.html
                .put(Message.FIELD_TIMESTAMP, typeTimeWithMillis())
                .put(Message.FIELD_STREAMS, notAnalyzedString())
                // to support wildcard searches in source we need to lowercase the content (wildcard search lowercases search term)
                .put(Message.FIELD_SOURCE, analyzedString("analyzer_keyword", true));

        builder.putAll(gl2ProcessingFields());

        if (customFieldMappings != null) {
            customFieldMappings.stream()
                    .filter(customMapping -> !FIELDS_UNCHANGEABLE_BY_CUSTOM_MAPPINGS.contains(customMapping.fieldName())) //someone might have hardcoded reserved field mapping on MongoDB level, bypassing checks
                    .forEach(customMapping -> builder.put(customMapping.fieldName(), type(customMapping.toPhysicalType())));
        }

        //those FIELD_FULL_MESSAGE field have not been yet made reserved, so it can be added to ImmutableMap only if they do not exist in Custom Mapping
        if (customFieldMappings == null || !customFieldMappings.containsCustomMappingForField(Message.FIELD_FULL_MESSAGE)) {
            builder.put(Message.FIELD_FULL_MESSAGE, analyzedString(analyzer, false));
        }

        return builder.build();
    }

    Map<String, Object> analyzedString(String analyzer, boolean fieldData) {
        return ImmutableMap.of(
                "type", "text",
                "analyzer", analyzer,
                "fielddata", fieldData);
    }

    protected Map<String, Object> type(final String type) {
        return ImmutableMap.of("type", type);
    }

    private Map<String, Boolean> enabled() {
        return ImmutableMap.of("enabled", true);
    }
}
