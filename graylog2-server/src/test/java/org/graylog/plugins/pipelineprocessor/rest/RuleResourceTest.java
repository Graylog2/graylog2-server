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
package org.graylog.plugins.pipelineprocessor.rest;

import com.google.common.collect.ImmutableSet;
import jakarta.ws.rs.ForbiddenException;
import org.graylog.plugins.pipelineprocessor.db.PaginatedRuleService;
import org.graylog.plugins.pipelineprocessor.db.PipelineDao;
import org.graylog.plugins.pipelineprocessor.db.PipelineService;
import org.graylog.plugins.pipelineprocessor.db.PipelineServiceHelper;
import org.graylog.plugins.pipelineprocessor.db.RuleDao;
import org.graylog.plugins.pipelineprocessor.db.RuleMetricsConfigDto;
import org.graylog.plugins.pipelineprocessor.db.RuleMetricsConfigService;
import org.graylog.plugins.pipelineprocessor.db.RuleService;
import org.graylog.plugins.pipelineprocessor.parser.FunctionRegistry;
import org.graylog.plugins.pipelineprocessor.simulator.RuleSimulator;
import org.graylog2.security.SecurityTestUtils;
import org.graylog2.streams.StreamService;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.graylog2.shared.utilities.StringUtils.f;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;


@MockitoSettings(strictness = Strictness.WARN)
@ExtendWith(MockitoExtension.class)
public class RuleResourceTest {

    @Mock
    RuleService ruleService;

    @Mock
    PipelineService pipelineService;

    @Mock
    RuleMetricsConfigService ruleMetricsConfigService;

    @Mock
    PaginatedRuleService paginatedRuleService;

    @Mock
    FunctionRegistry functionRegistry;

    @Mock
    PipelineServiceHelper pipelineServiceHelper;

    @Mock
    StreamService streamService;

    @Mock
    RuleSimulator ruleSimulator;
    @Mock
    PipelineRuleService pipelineRuleService;

    RuleResource underTest;

    @BeforeEach
    public void setup() {
        underTest = new RuleResource(ruleService, ruleSimulator, pipelineService, ruleMetricsConfigService,
                pipelineRuleService, paginatedRuleService, functionRegistry, pipelineServiceHelper);
    }

    @AfterEach
    public void tearDown() {
        SecurityTestUtils.clearSecurityContext();
    }

    @Test
    public void updateMetricsConfig_rejectsUserWithoutTypeLevelRuleEditPermission() {
        final RuleResource resource = withPermissions("pipeline:edit", "pipeline_rule:read", "pipeline_rule:edit:rule-1");

        assertThatThrownBy(() -> resource.updateMetricsConfig(RuleMetricsConfigDto.builder().metricsEnabled(true).build()))
                .isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(ruleMetricsConfigService);
    }

    @Test
    public void updateMetricsConfig_savesConfigWithRuleEditPermission() {
        final RuleMetricsConfigDto config = RuleMetricsConfigDto.builder().metricsEnabled(true).build();
        when(ruleMetricsConfigService.save(config)).thenReturn(config);

        assertThat(withPermissions("pipeline_rule:edit").updateMetricsConfig(config)).isEqualTo(config);
    }

    private RuleResource withPermissions(String... permissions) {
        SecurityTestUtils.setupSecurityContext("test_user", "test_role", Set.of(permissions));
        return SecurityTestUtils.injectSecurityManager(underTest, RuleResource.class);
    }

    @Test
    public void prepareContextForPaginatedResponse_returnsEmptyMapOnEmptyListOfRules() {
        assertThat(underTest.prepareContextForPaginatedResponse(List.of()))
                .isEqualTo(Map.of("used_in_pipelines", Map.of()));
    }

    @Test
    public void prepareContextForPaginatedResponse_returnsEmptyRuleMapIfRulesNotUsedByPipelines() {
        final List<RuleDao> rules = List.of(
                ruleDao("rule-1", "Rule 1"),
                ruleDao("rule-2", "Rule 2")
        );

        assertThat(underTest.prepareContextForPaginatedResponse(rules))
                .isEqualTo(Map.of("used_in_pipelines", Map.of(
                        "rule-1", List.of(),
                        "rule-2", List.of()
                )));
    }

    @Test
    public void prepareContextForPaginatedResponse_returnsRuleUsageMapIfRulesUsedByPipelines() {
        final List<RuleDao> rules = List.of(
                ruleDao("rule-1", "Rule 1"),
                ruleDao("rule-2", "Rule 2"),
                ruleDao("rule-3", "Rule 3"),
                ruleDao("rule-4", "Rule 4")
        );

        when(pipelineServiceHelper.groupByRuleName(any(), eq(ImmutableSet.of("Rule 1", "Rule 2", "Rule 3", "Rule 4"))))
                .thenReturn(Map.of(
                        "Rule 1", List.of(pipelineDao("pipeline-1", "Pipeline 1")),
                        "Rule 2", List.of(pipelineDao("pipeline-2", "Pipeline 2")),
                        "Rule 3", List.of(
                                pipelineDao("pipeline-1", "Pipeline 1"),
                                pipelineDao("pipeline-2", "Pipeline 2"),
                                pipelineDao("pipeline-3", "Pipeline 3")
                        ),
                        "Rule 4", List.of()
                ));

        assertThat(underTest.prepareContextForPaginatedResponse(rules))
                .isEqualTo(Map.of("used_in_pipelines", Map.of(
                        "rule-1", List.of(PipelineCompactSource.create("pipeline-1", "Pipeline 1")),
                        "rule-2", List.of(PipelineCompactSource.create("pipeline-2", "Pipeline 2")),
                        "rule-3", List.of(
                                PipelineCompactSource.create("pipeline-1", "Pipeline 1"),
                                PipelineCompactSource.create("pipeline-2", "Pipeline 2"),
                                PipelineCompactSource.create("pipeline-3", "Pipeline 3")
                        ),
                        "rule-4", List.of()
                )));
    }

    public RuleDao ruleDao(String id, String title) {
        return RuleDao.create(id, null, title, null, f("""
                rule "%s"
                when true
                then
                   debug("OK");
                end""", title), null, null, null, null);
    }

    private PipelineDao pipelineDao(String id, String title) {
        return PipelineDao.builder()
                .id(id)
                .title(title)
                .description("Description")
                .createdAt(DateTime.now(DateTimeZone.UTC))
                .modifiedAt(DateTime.now(DateTimeZone.UTC))
                .source("Source")
                .build();
    }
}
