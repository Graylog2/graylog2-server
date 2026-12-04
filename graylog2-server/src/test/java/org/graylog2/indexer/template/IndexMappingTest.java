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

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.graylog2.indexer.indexset.CustomFieldMapping;
import org.graylog2.indexer.indexset.CustomFieldMappings;
import org.graylog2.indexer.indexset.IndexSetMappingTemplate;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.graylog2.storage.SearchVersion;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mockito;
import org.skyscreamer.jsonassert.JSONAssert;

import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

import static org.graylog2.plugin.Message.FIELDS_UNCHANGEABLE_BY_CUSTOM_MAPPINGS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class IndexMappingTest {

    private static final ObjectMapper objectMapper = new ObjectMapperProvider().get();

    private IndexSetMappingTemplate indexSetMappingTemplate;

    @BeforeEach
    void setUp() {
        indexSetMappingTemplate = mock(IndexSetMappingTemplate.class);
        when(indexSetMappingTemplate.indexAnalyzer()).thenReturn("standard");
        when(indexSetMappingTemplate.indexWildcard()).thenReturn("sampleIndexTemplate");
        when(indexSetMappingTemplate.fieldLimit()).thenReturn(null);
        when(indexSetMappingTemplate.dynamicMappingDisabled()).thenReturn(null);
    }

    @Test
    void doesNotAllowOverridingBlacklistedFieldsWithCustomMapping() {
        IndexMapping indexMapping = new IndexMapping7();
        for (String blackListedField : FIELDS_UNCHANGEABLE_BY_CUSTOM_MAPPINGS) {
            final Map<String, Map<String, Object>> fieldProperties = indexMapping.fieldProperties("english", new CustomFieldMappings(List.of(new CustomFieldMapping(blackListedField, "geo-point"))));
            final Map<String, Object> forBlackListedField = fieldProperties.get(blackListedField);
            assertTrue(forBlackListedField == null || !forBlackListedField.get("type").equals("geo_point"));
        }
    }

    @Test
    void allowsOverridingNonBlacklistedFieldsWithCustomMapping() {
        IndexMapping indexMapping = new IndexMapping7();
        final Map<String, Map<String, Object>> fieldProperties = indexMapping.fieldProperties("english", new CustomFieldMappings(List.of(new CustomFieldMapping("sampleField", "geo-point"))));
        final Map<String, Object> forSampleField = fieldProperties.get("sampleField");
        assertEquals("geo_point", forSampleField.get("type"));

    }

    @ParameterizedTest
    @CsvSource({
            "7.0.0, expected_template7.json",
            "OpenSearch:1.2.3, expected_template7.json"
    })
    void createsValidMappingTemplates(final String versionString, final String expectedTemplateFileName) throws Exception {
        final SearchVersion version = SearchVersion.decode(versionString);
        final IndexMappingTemplate mapping = new MessageIndexTemplateProvider().create(version, Mockito.mock(IndexTemplateConfig.class));

        var template = mapping.toTemplate(indexSetMappingTemplate);
        final String fixture = resourceFile(expectedTemplateFileName);

        JSONAssert.assertEquals(json(template), fixture, true);
    }

    @Test
    void setsFieldLimitOnlyWhenConfigured() {
        final IndexMapping indexMapping = new IndexMapping7();

        assertTrue(objectMapper.valueToTree(indexMapping.toTemplate(indexSetMappingTemplate))
                .at("/settings/index/mapping").isMissingNode());

        when(indexSetMappingTemplate.fieldLimit()).thenReturn(1500);
        assertEquals(1500, objectMapper.valueToTree(indexMapping.toTemplate(indexSetMappingTemplate))
                .at("/settings/index/mapping/total_fields/limit").asInt());
    }

    @Test
    void disablesDynamicMappingOnlyWhenConfigured() {
        final IndexMapping indexMapping = new IndexMapping7();

        final JsonNode defaultMappings = objectMapper.valueToTree(indexMapping.toTemplate(indexSetMappingTemplate)).at("/mappings");
        assertTrue(defaultMappings.at("/dynamic").isMissingNode());
        assertFalse(defaultMappings.at("/dynamic_templates").isMissingNode());

        when(indexSetMappingTemplate.dynamicMappingDisabled()).thenReturn(true);
        final JsonNode mappings = objectMapper.valueToTree(indexMapping.toTemplate(indexSetMappingTemplate)).at("/mappings");
        assertFalse(mappings.at("/dynamic").asBoolean(true));
        assertEquals("keyword", mappings.at("/properties/gl2_source_input/type").asText());
        assertEquals("keyword", mappings.at("/properties/gl2_source_node/type").asText());
        assertEquals("keyword", mappings.at("/properties/gl2_source_cluster_id/type").asText());
        assertEquals("keyword", mappings.at("/properties/gl2_source_node_id/type").asText());
        assertEquals("long", mappings.at("/properties/gl2_remote_port/type").asText());
        assertEquals("keyword", mappings.at("/properties/gl2_message_id/type").asText());
    }

    private String json(Object value) throws JsonProcessingException {
        return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(value);
    }

    private String resourceFile(String filename) {
        try {
            final URL resource = this.getClass().getResource(filename);
            if (resource == null) {
                Assertions.fail("Unable to find resource file for test: " + filename);
            }
            final Path path = Paths.get(resource.toURI());
            final byte[] bytes = Files.readAllBytes(path);
            return new String(bytes, StandardCharsets.UTF_8);
        } catch (IOException | URISyntaxException e) {
            throw new RuntimeException(e);
        }
    }
}
