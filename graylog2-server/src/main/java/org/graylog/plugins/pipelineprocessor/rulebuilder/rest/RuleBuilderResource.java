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
package org.graylog.plugins.pipelineprocessor.rulebuilder.rest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.inject.Inject;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.apache.shiro.authz.annotation.RequiresAuthentication;
import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.graylog.plugins.pipelineprocessor.ast.Rule;
import org.graylog.plugins.pipelineprocessor.ast.functions.FunctionDescriptor;
import org.graylog.plugins.pipelineprocessor.audit.PipelineProcessorAuditEventTypes;
import org.graylog.plugins.pipelineprocessor.rest.PipelineRestPermissions;
import org.graylog.plugins.pipelineprocessor.rest.PipelineRuleService;
import org.graylog.plugins.pipelineprocessor.rest.RuleResource;
import org.graylog.plugins.pipelineprocessor.rest.RuleSource;
import org.graylog.plugins.pipelineprocessor.rulebuilder.RuleBuilder;
import org.graylog.plugins.pipelineprocessor.rulebuilder.RuleBuilderRegistry;
import org.graylog.plugins.pipelineprocessor.rulebuilder.db.RuleFragment;
import org.graylog.plugins.pipelineprocessor.rulebuilder.parser.RuleBuilderService;
import org.graylog.plugins.pipelineprocessor.rulebuilder.parser.validation.ValidatorService;
import org.graylog.plugins.pipelineprocessor.simulator.RuleSimulator;
import org.graylog2.audit.jersey.AuditEvent;
import org.graylog2.audit.jersey.NoAuditEvent;
import org.graylog2.database.NotFoundException;
import org.graylog2.database.entities.DefaultEntityScope;
import org.graylog2.plugin.Message;
import org.graylog2.plugin.rest.PluginRestResource;
import org.graylog2.shared.rest.PublicCloudAPI;
import org.graylog2.shared.rest.resources.RestResource;

import java.util.Collection;
import java.util.Comparator;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@PublicCloudAPI
@Tag(name = "Pipelines/Rulebuilder", description = "Rules for the pipeline message processor generated using the rulebuilder")
@Path("/system/pipelines/rulebuilder")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@RequiresAuthentication
public class RuleBuilderResource extends RestResource implements PluginRestResource {
    private final RuleBuilderRegistry ruleBuilderRegistry;
    private final RuleResource ruleResource;
    private final RuleBuilderService ruleBuilderParser;
    private final ValidatorService validatorService;
    private final RuleSimulator ruleSimulator;
    private final PipelineRuleService pipelineRuleService;


    @Inject
    public RuleBuilderResource(RuleBuilderRegistry ruleBuilderRegistry,
                               RuleResource ruleResource,
                               RuleBuilderService ruleBuilderParser, ValidatorService validatorService, RuleSimulator ruleSimulator, PipelineRuleService pipelineRuleService) {
        this.ruleBuilderRegistry = ruleBuilderRegistry;
        this.ruleResource = ruleResource;
        this.ruleBuilderParser = ruleBuilderParser;
        this.validatorService = validatorService;
        this.ruleSimulator = ruleSimulator;
        this.pipelineRuleService = pipelineRuleService;
    }

    @Operation(summary = "Create a processing rule from rule builder", description = "")
    @POST
    @RequiresPermissions(PipelineRestPermissions.PIPELINE_RULE_CREATE)
    @AuditEvent(type = PipelineProcessorAuditEventTypes.RULE_CREATE)
    public RuleBuilderDto createFromBuilder(@Parameter(name = "rule", required = true) @NotNull RuleBuilderDto ruleBuilderDto) {
        try {
            validatorService.validateAndFailFast(ruleBuilderDto);
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException(exception.getMessage());
        }

        RuleSource ruleSource = toRuleSource(ruleBuilderDto, false);
        final RuleSource stored = ruleResource.createFromParser(ruleSource);
        return ruleBuilderDto.toBuilder()
                .id(stored.id())
                .build();
    }

    @Operation(summary = "Update a processing rule from rule builder", description = "")
    @Path("/{id}")
    @PUT
    @RequiresPermissions(PipelineRestPermissions.PIPELINE_RULE_CREATE)
    @AuditEvent(type = PipelineProcessorAuditEventTypes.RULE_CREATE)
    public RuleBuilderDto updateFromBuilder(@Parameter(name = "id") @PathParam("id") String id,
                                            @Parameter(name = "rule", required = true) @NotNull RuleBuilderDto ruleBuilderDto) throws NotFoundException {
        RuleSource ruleSource = toRuleSource(ruleBuilderDto, false);
        final RuleSource stored = ruleResource.update(id, ruleSource);
        return ruleBuilderDto.toBuilder()
                .id(stored.id())
                .build();
    }

    @Operation(summary = "Get action descriptors for rule builder")
    @Path("/actions")
    @GET
    public Collection<Object> actions() {
        return ruleBuilderRegistry.actions()
                .values().stream()
                .map(RuleFragment::descriptor)
                .sorted(Comparator.comparing(FunctionDescriptor::ruleBuilderName))
                .collect(Collectors.toList());
    }

    @Operation(summary = "Get condition descriptors for ruleBuilder")
    @Path("/conditions")
    @GET
    public Collection<Object> conditions() {
        return ruleBuilderRegistry.conditions()
                .values().stream()
                .map(RuleFragment::descriptor)
                .sorted(Comparator.comparing(FunctionDescriptor::ruleBuilderName))
                .collect(Collectors.toList());
    }

    @Operation(summary = "Validate rule builder")
    @Path("/validate")
    @POST
    @RequiresPermissions(PipelineRestPermissions.PIPELINE_RULE_CREATE)
    @NoAuditEvent("Used to validate rule builder")
    public RuleBuilderDto validate(@Parameter(name = "rule", required = true) @NotNull RuleBuilderDto ruleBuilderDto) {
        final RuleBuilderDto validated = validatorService.validate(ruleBuilderDto);
        return validated.toBuilder()
                .ruleBuilder(ruleBuilderParser.generateTitles(validated.ruleBuilder()))
                .build();
    }

    @Operation(summary = "Simulate a single processing rule created by the rule builder")
    @Path("/simulate")
    @POST
    @RequiresPermissions(PipelineRestPermissions.PIPELINE_RULE_CREATE)
    @NoAuditEvent("Only used to simulate a rule builder")
    public RuleBuilderSimulatorResponse simulate(@Parameter(name = "rule", required = true) @NotNull SimulateRuleBuilderRequest simulateRuleBuilderRequest) {
        Message message = ruleSimulator.createMessage(simulateRuleBuilderRequest.message());

        RuleSource ruleSourceConditions = RuleSource.builder()
                .source(generateSource(() -> ruleBuilderParser.generateSimulatorRuleSourceEvaluatingConditions(simulateRuleBuilderRequest.ruleBuilderDto().ruleBuilder())))
                .build();
        final Rule rule1 = pipelineRuleService.parseRuleOrThrow(ruleSourceConditions.id(), ruleSourceConditions.source(), true);
        final Message conditionResult = ruleSimulator.simulate(rule1, message);

        RuleSource ruleSource = toRuleSource(simulateRuleBuilderRequest.ruleBuilderDto(), true);
        final Rule rule2 = pipelineRuleService.parseRuleOrThrow(ruleSource.id(), ruleSource.source(), true);

        final Message result = ruleSimulator.simulate(rule2, conditionResult);

        return new RuleBuilderSimulatorResponse(result);
    }

    private RuleSource toRuleSource(RuleBuilderDto ruleBuilderDto, boolean generateSimulatorFields) {
        final RuleBuilder ruleBuilder = (generateSimulatorFields) ? ruleBuilderDto.ruleBuilder() :
                ruleBuilderDto.ruleBuilder().normalize();
        return RuleSource.builder()
                .scope(DefaultEntityScope.NAME)
                .title(ruleBuilderDto.title())
                .description(ruleBuilderDto.description())
                .ruleBuilder(ruleBuilderParser.generateTitles(ruleBuilder))
                .source(generateSource(() -> ruleBuilderParser.generateRuleSource(ruleBuilderDto.title(), ruleBuilder, generateSimulatorFields)))
                .simulatorMessage(ruleBuilderDto.simulatorMessage())
                .build();
    }

    private static String generateSource(Supplier<String> generator) {
        try {
            return generator.get();
        } catch (IllegalArgumentException e) {
            throw new BadRequestException(e.getMessage(), e);
        }
    }

}
