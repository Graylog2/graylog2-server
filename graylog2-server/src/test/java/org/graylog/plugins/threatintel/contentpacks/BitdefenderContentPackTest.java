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
package org.graylog.plugins.threatintel.contentpacks;

import com.codahale.metrics.MetricRegistry;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.NamedType;
import com.google.common.io.Resources;
import org.graylog.grn.GRNRegistry;
import org.graylog.plugins.pipelineprocessor.ast.Pipeline;
import org.graylog.plugins.pipelineprocessor.ast.Rule;
import org.graylog.plugins.pipelineprocessor.ast.functions.Function;
import org.graylog.plugins.pipelineprocessor.functions.conversion.StringConversion;
import org.graylog.plugins.pipelineprocessor.functions.messages.HasField;
import org.graylog.plugins.pipelineprocessor.functions.messages.SetField;
import org.graylog.plugins.pipelineprocessor.functions.messages.SetFields;
import org.graylog.plugins.pipelineprocessor.functions.strings.StartsWith;
import org.graylog.plugins.pipelineprocessor.parser.FunctionRegistry;
import org.graylog.plugins.pipelineprocessor.parser.PipelineRuleParser;
import org.graylog.plugins.threatintel.adapters.bitdefender.BitdefenderIntelDataAdapter;
import org.graylog.plugins.threatintel.adapters.bitdefender.BitdefenderIpBlocklistDataAdapter;
import org.graylog.plugins.threatintel.functions.bitdefender.BitdefenderBlocklistIpLookupFunction;
import org.graylog.plugins.threatintel.functions.bitdefender.BitdefenderCveLookupFunction;
import org.graylog.plugins.threatintel.functions.bitdefender.BitdefenderDomainLookupFunction;
import org.graylog.plugins.threatintel.functions.bitdefender.BitdefenderFileHashLookupFunction;
import org.graylog.plugins.threatintel.functions.bitdefender.BitdefenderIpLookupFunction;
import org.graylog.plugins.threatintel.functions.bitdefender.BitdefenderLookupTables;
import org.graylog.plugins.threatintel.functions.bitdefender.BitdefenderUrlLookupFunction;
import org.graylog.plugins.threatintel.functions.misc.PrivateNetLookupFunction;
import org.graylog2.contentpacks.model.ContentPack;
import org.graylog2.contentpacks.model.ContentPackV1;
import org.graylog2.contentpacks.model.entities.EntityV1;
import org.graylog2.contentpacks.model.entities.LookupDataAdapterEntity;
import org.graylog2.contentpacks.model.entities.LookupTableEntity;
import org.graylog2.contentpacks.model.entities.references.ReferenceMapUtils;
import org.graylog2.contentpacks.model.entities.references.ValueReference;
import org.graylog2.contentpacks.model.parameters.Parameter;
import org.graylog2.jackson.InputConfigurationBeanDeserializerModifier;
import org.graylog2.lookup.LookupTableService;
import org.graylog2.plugin.lookup.LookupDataAdapterConfiguration;
import org.graylog2.security.encryption.EncryptedValueService;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Verifies the Bitdefender content pack: it deserializes, the API token parameter is encrypted when the adapter
 * configurations are resolved (as the content pack facade does on install), the lookup tables match the names used
 * by the pipeline functions, and all pipeline rules and the pipeline parse with the registered functions.
 */
class BitdefenderContentPackTest {
    private static final String RESOURCE = "org/graylog/plugins/threatintel/contentpacks/bitdefender-threat-intelligence-content-pack.json";

    private final EncryptedValueService encryptedValueService = new EncryptedValueService("1234567890abcdefghijklmnopqrstuvwxyz");
    private ObjectMapper objectMapper;
    private ContentPackV1 contentPack;

    @BeforeEach
    void setUp() throws Exception {
        objectMapper = new ObjectMapperProvider(getClass().getClassLoader(),
                Set.of(new NamedType(BitdefenderIntelDataAdapter.Config.class, BitdefenderIntelDataAdapter.NAME),
                        new NamedType(BitdefenderIpBlocklistDataAdapter.Config.class, BitdefenderIpBlocklistDataAdapter.NAME)),
                encryptedValueService, GRNRegistry.createWithBuiltinTypes(),
                InputConfigurationBeanDeserializerModifier.withoutConfig()).get();
        contentPack = (ContentPackV1) objectMapper.readValue(Resources.getResource(RESOURCE), ContentPack.class);
    }

    private List<EntityV1> entitiesOfType(String type) {
        return contentPack.entities().stream()
                .map(EntityV1.class::cast)
                .filter(entity -> entity.type().name().equals(type))
                .toList();
    }

    @Test
    void adaptersResolveWithEncryptedToken() {
        assertThat(contentPack.parameters()).extracting(Parameter::name).containsExactly("BITDEFENDER_API_TOKEN");
        final Map<String, ValueReference> parameters = Map.of("BITDEFENDER_API_TOKEN", ValueReference.of("secret-token"));

        final List<EntityV1> adapters = entitiesOfType("lookup_adapter");
        assertThat(adapters).hasSize(6);
        for (EntityV1 adapter : adapters) {
            final LookupDataAdapterEntity adapterEntity = objectMapper.convertValue(adapter.data(), LookupDataAdapterEntity.class);
            final LookupDataAdapterConfiguration config = objectMapper.convertValue(
                    ReferenceMapUtils.toValueMap(adapterEntity.configuration(), parameters), LookupDataAdapterConfiguration.class);

            assertThat(config.validate()).isEmpty();
            if (config instanceof BitdefenderIntelDataAdapter.Config intelConfig) {
                assertThat(encryptedValueService.decrypt(intelConfig.apiToken())).isEqualTo("secret-token");
            } else {
                assertThat(config).isInstanceOf(BitdefenderIpBlocklistDataAdapter.Config.class);
                assertThat(encryptedValueService.decrypt(((BitdefenderIpBlocklistDataAdapter.Config) config).apiToken()))
                        .isEqualTo("secret-token");
            }
        }
    }

    @Test
    void lookupTablesMatchFunctionTableNames() {
        final Set<String> tableNames = entitiesOfType("lookup_table").stream()
                .map(entity -> objectMapper.convertValue(entity.data(), LookupTableEntity.class).name().asString(Map.of()))
                .collect(Collectors.toSet());
        assertThat(tableNames).containsExactlyInAnyOrder(BitdefenderLookupTables.IP, BitdefenderLookupTables.DOMAIN,
                BitdefenderLookupTables.URL, BitdefenderLookupTables.FILE, BitdefenderLookupTables.CVE,
                BitdefenderLookupTables.IP_BLOCKLIST);
    }

    @Test
    void pipelineAndRulesParse() throws Exception {
        final LookupTableService lookupTableService = mock(LookupTableService.class, Answers.RETURNS_DEEP_STUBS);
        final Map<String, Function<?>> functions = new HashMap<>();
        functions.put("has_field", new HasField());
        functions.put("set_field", new SetField());
        functions.put("set_fields", new SetFields());
        functions.put("to_string", new StringConversion());
        functions.put("starts_with", new StartsWith());
        functions.put(PrivateNetLookupFunction.NAME, new PrivateNetLookupFunction(new MetricRegistry()));
        functions.put(BitdefenderIpLookupFunction.NAME, new BitdefenderIpLookupFunction(lookupTableService));
        functions.put(BitdefenderDomainLookupFunction.NAME, new BitdefenderDomainLookupFunction(lookupTableService));
        functions.put(BitdefenderUrlLookupFunction.NAME, new BitdefenderUrlLookupFunction(lookupTableService));
        functions.put(BitdefenderFileHashLookupFunction.NAME, new BitdefenderFileHashLookupFunction(lookupTableService));
        functions.put(BitdefenderCveLookupFunction.NAME, new BitdefenderCveLookupFunction(lookupTableService));
        functions.put(BitdefenderBlocklistIpLookupFunction.NAME, new BitdefenderBlocklistIpLookupFunction(lookupTableService));
        final PipelineRuleParser parser = new PipelineRuleParser(new FunctionRegistry(functions));

        final List<EntityV1> ruleEntities = entitiesOfType("pipeline_rule");
        assertThat(ruleEntities).hasSize(7);
        final Set<String> ruleNames = new HashSet<>();
        for (EntityV1 ruleEntity : ruleEntities) {
            final Rule rule = parser.parseRule(ruleEntity.data().path("source").path("@value").asText(), false);
            ruleNames.add(rule.name());
        }

        final List<EntityV1> pipelineEntities = entitiesOfType("pipeline");
        assertThat(pipelineEntities).hasSize(1);
        final List<Pipeline> pipelines = parser.parsePipelines(pipelineEntities.get(0).data().path("source").path("@value").asText());
        assertThat(pipelines).hasSize(1);
        final Set<String> referencedRules = pipelines.get(0).stages().stream()
                .flatMap(stage -> stage.ruleReferences().stream())
                .collect(Collectors.toSet());
        assertThat(referencedRules).isEqualTo(ruleNames);
    }
}
