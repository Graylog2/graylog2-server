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
package org.graylog.events.rest;


import com.codahale.metrics.annotation.Timed;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.ImmutableMap;
import com.mongodb.client.model.Filters;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.InternalServerErrorException;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.apache.commons.lang3.StringUtils;
import org.apache.shiro.authz.annotation.RequiresAuthentication;
import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.bson.conversions.Bson;
import org.graylog.events.audit.EventsAuditEventTypes;
import org.graylog.events.context.EventDefinitionContextService;
import org.graylog.events.processor.DBEventDefinitionService;
import org.graylog.events.processor.EventDefinition;
import org.graylog.events.processor.EventDefinitionConfiguration;
import org.graylog.events.processor.EventDefinitionDto;
import org.graylog.events.processor.EventDefinitionEnableException;
import org.graylog.events.processor.EventDefinitionHandler;
import org.graylog.events.processor.EventDefinitionNormalizers;
import org.graylog.events.processor.EventProcessorConfig;
import org.graylog.events.processor.EventProcessorEngine;
import org.graylog.events.processor.EventProcessorException;
import org.graylog.events.processor.EventProcessorParameters;
import org.graylog.events.processor.EventProcessorParametersWithTimerange;
import org.graylog.events.processor.EventResolver;
import org.graylog.events.processor.TacticsTechniquesNormalizer;
import org.graylog.events.processor.TacticsTechniquesValidator;
import org.graylog.grn.GRNTypes;
import org.graylog.plugins.views.startpage.recentActivities.RecentActivityService;
import org.graylog.scheduler.schedule.CronUtils;
import org.graylog.security.UserContext;
import org.graylog.security.shares.CreateEntityRequest;
import org.graylog.security.shares.EntitySharesService;
import org.graylog2.audit.AuditEventSender;
import org.graylog2.audit.jersey.AuditEvent;
import org.graylog2.audit.jersey.NoAuditEvent;
import org.graylog2.database.PaginatedList;
import org.graylog2.database.entities.NonDeletableSystemScope;
import org.graylog2.database.entities.source.DBEntitySourceService;
import org.graylog2.database.filtering.DbQueryCreator;
import org.graylog2.database.utils.SourcedMongoEntityUtils;
import org.graylog2.plugin.rest.PluginRestResource;
import org.graylog2.plugin.rest.ValidationFailureException;
import org.graylog2.plugin.rest.ValidationResult;
import org.graylog2.rest.bulk.AuditParams;
import org.graylog2.rest.bulk.BulkExecutor;
import org.graylog2.rest.bulk.SequentialBulkExecutor;
import org.graylog2.rest.bulk.model.BulkOperationRequest;
import org.graylog2.rest.bulk.model.BulkOperationResponse;
import org.graylog2.rest.models.PaginatedResponse;
import org.graylog2.rest.models.SortOrder;
import org.graylog2.rest.models.tools.responses.PageListResponse;
import org.graylog2.rest.resources.entities.EntityAttribute;
import org.graylog2.rest.resources.entities.EntityDefaults;
import org.graylog2.rest.resources.entities.FilterOption;
import org.graylog2.rest.resources.entities.Sorting;
import org.graylog2.search.SearchQueryField;
import org.graylog2.shared.rest.PublicCloudAPI;
import org.graylog2.shared.rest.resources.RestResource;
import org.graylog2.shared.security.RestPermissions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static org.graylog2.shared.utilities.StringUtils.f;

@PublicCloudAPI
@Tag(name = "Events/Definitions", description = "Event definition management")
@Path("/events/definitions")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiresAuthentication
public class EventDefinitionsResource extends RestResource implements PluginRestResource {
    private static final Logger LOG = LoggerFactory.getLogger(EventDefinitionsResource.class);

    private static final int TAG_SUGGESTIONS_MAX_LIMIT = 100;
    private static final String DEFAULT_SORT_FIELD = "title";
    private static final String DEFAULT_SORT_DIRECTION = "asc";
    private static final List<EntityAttribute> attributes = List.of(
            EntityAttribute.builder().id("title").title("Title").searchable(true).build(),
            EntityAttribute.builder().id("description").title("Description").searchable(true).build(),
            EntityAttribute.builder().id("priority").title("Priority").type(SearchQueryField.Type.INT).build(),
            EntityAttribute.builder().id("status").title("Status").type(SearchQueryField.Type.STRING)
                    .dbField(EventDefinitionDto.FIELD_STATE)
                    .sortable(true)
                    .filterable(true)
                    .filterOptions(Set.of(
                            FilterOption.create("ENABLED", "Enabled"),
                            FilterOption.create("DISABLED", "Disabled")
                    ))
                    .bsonFilterCreator((name, value) -> Filters.eq(name, value.getValue().toString()))
                    .build(),
            EntityAttribute.builder().id("type").title("Event Definition Type").type(SearchQueryField.Type.STRING)
                    .dbField(EventDefinitionDto.FIELD_CONFIG + "." + EventProcessorConfig.TYPE_FIELD)
                    // Not sortable: A DB sort on the raw config.type wouldn't match the display-name labels shown.
                    .sortable(false)
                    .filterable(true)
                    .bsonFilterCreator((name, value) -> Filters.eq(name, value.getValue().toString()))
                    .build(),
            EntityAttribute.builder().id(SourcedMongoEntityUtils.FILTERABLE_FIELD).title("Source")
                    .type(SearchQueryField.Type.STRING)
                    .sortable(false)
                    .filterable(true)
                    .filterOptions(DBEntitySourceService.FILTER_OPTIONS)
                    .build(),
            EntityAttribute.builder().id(EventDefinitionDto.FIELD_MATCHED_AT).title("Last Matched")
                    .type(SearchQueryField.Type.DATE)
                    .sortable(true)
                    .build()
            // Note: `tags` and `tactics_techniques` are not listed here — see comment on dbQueryCreator below.
    );
    private static final EntityDefaults settings = EntityDefaults.builder()
            .sort(Sorting.create(DEFAULT_SORT_FIELD, Sorting.Direction.valueOf(DEFAULT_SORT_DIRECTION.toUpperCase(Locale.ROOT))))
            .build();

    private final DBEventDefinitionService dbService;
    private final EventDefinitionHandler eventDefinitionHandler;
    private final EventDefinitionContextService contextService;
    private final EventProcessorEngine engine;
    private final EventDefinitionConfiguration eventDefinitionConfiguration;
    private final DbQueryCreator dbQueryCreator;
    private final RecentActivityService recentActivityService;
    private final BulkExecutor<EventDefinitionDto, UserContext> bulkDeletionExecutor;
    private final BulkExecutor<EventDefinitionDto, UserContext> bulkScheduleExecutor;
    private final BulkExecutor<EventDefinitionDto, UserContext> bulkUnscheduleExecutor;
    private final EventResolver eventResolver;
    private final EntitySharesService entitySharesService;
    private final TacticsTechniquesValidator tacticsTechniquesValidator;
    private final EventDefinitionNormalizers normalizers;

    @Inject
    public EventDefinitionsResource(DBEventDefinitionService dbService,
                                    EventDefinitionHandler eventDefinitionHandler,
                                    EventDefinitionContextService contextService,
                                    EventProcessorEngine engine,
                                    RecentActivityService recentActivityService,
                                    AuditEventSender auditEventSender,
                                    ObjectMapper objectMapper,
                                    EventResolver eventResolver,
                                    EventDefinitionConfiguration eventDefinitionConfiguration,
                                    EntitySharesService entitySharesService,
                                    TacticsTechniquesValidator tacticsTechniquesValidator,
                                    EventDefinitionNormalizers normalizers
    ) {
        this.dbService = dbService;
        this.eventDefinitionHandler = eventDefinitionHandler;
        this.contextService = contextService;
        this.engine = engine;
        this.eventDefinitionConfiguration = eventDefinitionConfiguration;
        // Tags are registered as extraSearchFields instead of in the attributes list because
        // the frontend adds a tags attribute with a custom filter_component (EventDefinitionTagsFilter).
        // Including it in both places would cause a duplicate column.
        // extraSearchFields makes `tags:phishing` work in the search bar (OR-joined by SearchQueryParser)
        // while the filter UI applies multi-tag OR via the predicate in `getPage`.
        // tactics_techniques is also registered here so API search (`tactics_techniques:T1059`) works,
        // without exposing it as a default column on the Event Definitions list (gated to enterprise UI).
        this.dbQueryCreator = new DbQueryCreator(EventDefinitionDto.FIELD_TITLE, attributes,
                Map.of("id", SearchQueryField.create("_id", SearchQueryField.Type.OBJECT_ID),
                       EventDefinitionDto.FIELD_TAGS, SearchQueryField.create(EventDefinitionDto.FIELD_TAGS),
                       EventDefinitionDto.FIELD_TACTICS_TECHNIQUES, SearchQueryField.create(EventDefinitionDto.FIELD_TACTICS_TECHNIQUES)));
        this.recentActivityService = recentActivityService;
        this.bulkDeletionExecutor = new SequentialBulkExecutor<>(this::delete, auditEventSender, objectMapper);
        this.bulkScheduleExecutor = new SequentialBulkExecutor<>(this::schedule, auditEventSender, objectMapper);
        this.bulkUnscheduleExecutor = new SequentialBulkExecutor<>(this::unschedule, auditEventSender, objectMapper);
        this.eventResolver = eventResolver;
        this.entitySharesService = entitySharesService;
        this.tacticsTechniquesValidator = tacticsTechniquesValidator;
        this.normalizers = normalizers;
    }

    @GET
    @Timed
    @Path("/paginated")
    @Operation(summary = "Get a paginated list of event definitions")
    @Produces(MediaType.APPLICATION_JSON)
    public PageListResponse<EventDefinitionDto> getPage(@Parameter(name = "page") @QueryParam("page") @DefaultValue("1") int page,
                                                        @Parameter(name = "per_page") @QueryParam("per_page") @DefaultValue("50") int perPage,
                                                        @Parameter(name = "query") @QueryParam("query") @DefaultValue("") String query,
                                                        @Parameter(name = "filters") @QueryParam("filters") List<String> filters,
                                                        @Parameter(name = "sort",
                                                                  description = "The field to sort the result on",
                                                                  required = true,
                                                                  schema = @Schema(allowableValues = {"title", "description", "priority", "status", "matched_at"}))
                                                        @DefaultValue(DEFAULT_SORT_FIELD) @QueryParam("sort") String sort,
                                                        @Parameter(name = "order", description = "The sort direction",
                                                                   schema = @Schema(allowableValues = {"asc", "desc"}))
                                                        @DefaultValue(DEFAULT_SORT_DIRECTION) @QueryParam("order") SortOrder order) {

        if ("status".equals(sort)) {
            sort = "state";
        }
        Predicate<EventDefinitionDto> predicate = event -> isPermitted(RestPermissions.EVENT_DEFINITIONS_READ, event.id());

        // Entity-source and tags filters are applied via predicate after the Mongo read.
        // Remaining filters (e.g., status) are handled by DbQueryCreator as MongoDB filters.
        final SourcedMongoEntityUtils.FilterPredicate<EventDefinitionDto> filterPredicate = SourcedMongoEntityUtils.handleScopedEntitySourceFilter(filters, predicate);
        predicate = filterPredicate.predicate();
        final List<String> remainingFilters = filterPredicate.filters() == null ? List.of() : filterPredicate.filters();
        final List<String> tagFilters = filterValues(remainingFilters, EventDefinitionDto.FIELD_TAGS);
        if (!tagFilters.isEmpty()) {
            predicate = predicate.and(event -> tagFilters.stream().anyMatch(event.tags()::contains));
        }
        final List<String> tacticsTechniquesFilters = TacticsTechniquesNormalizer.normalize(
                filterValues(remainingFilters, EventDefinitionDto.FIELD_TACTICS_TECHNIQUES));
        // Same gate as saving: with validation off, stored IDs may not be canonical, so any value is filterable.
        if (eventDefinitionConfiguration.isTacticsTechniquesValidationEnabled()) {
            final List<String> invalidIds = tacticsTechniquesFilters.stream()
                    .filter(id -> !TacticsTechniquesNormalizer.isValid(id))
                    .toList();
            if (!invalidIds.isEmpty()) {
                throw new BadRequestException("Invalid tactic/technique filter value(s): " + String.join(", ", invalidIds)
                        + ". Expected format: TA0000, T0000, or T0000.000.");
            }
        }

        // Strip tags and tactics_techniques filters before passing to DbQueryCreator: neither is a
        // filterable attribute (see the dbQueryCreator comment), so it would reject them.
        final List<String> dbFilters = remainingFilters.stream()
                .filter(f -> f == null || !(isFilterFor(f, EventDefinitionDto.FIELD_TAGS)
                        || isFilterFor(f, EventDefinitionDto.FIELD_TACTICS_TECHNIQUES)))
                .toList();

        final Bson baseDbQuery = dbQueryCreator.createDbQuery(dbFilters, query);
        // Tactics/techniques match in Mongo (any of the selected IDs) rather than in the predicate.
        final Bson dbQuery = tacticsTechniquesFilters.isEmpty() ? baseDbQuery :
                Filters.and(baseDbQuery, Filters.in(EventDefinitionDto.FIELD_TACTICS_TECHNIQUES, tacticsTechniquesFilters));

        final PaginatedList<EventDefinitionDto> result = dbService.searchPaginated(
                dbQuery,
                predicate,
                order.toBsonSort(sort),
                page,
                perPage);
        PaginatedList<EventDefinitionDto> definitionDtos = new PaginatedList<>(
                result.delegate(), result.pagination().total(), result.pagination().page(), result.pagination().perPage()
        );

        final ImmutableMap<String, Object> context = contextService.contextFor(result.delegate());
        final ImmutableMap<String, EventDefinitionContextService.SchedulerCtx> schedulerCtx =
                (ImmutableMap<String, EventDefinitionContextService.SchedulerCtx>) context.get(EventDefinitionContextService.SCHEDULER_KEY);

        final List<EventDefinitionDto> eventDefinitionDtos =
                result.delegate()
                        .stream()
                        .map(eventDefinition -> eventDefinition.toBuilder().schedulerCtx(schedulerCtx.get(eventDefinition.id())).build())
                        .toList();

        return PageListResponse.create(query, definitionDtos.pagination(),
                definitionDtos.pagination().total(), sort, order, eventDefinitionDtos, attributes, settings);
    }

    @GET
    @Path("/tags")
    @Operation(summary = "Suggest tag values across event definitions, optionally narrowed by case-insensitive substring match")
    public TagSuggestionsResponse suggestTags(@Parameter(name = "query") @QueryParam("query") @DefaultValue("") String query,
                                              @Parameter(name = "limit") @QueryParam("limit") @DefaultValue("10") int limit) {
        final int boundedLimit = Math.max(1, Math.min(limit, TAG_SUGGESTIONS_MAX_LIMIT));

        if (isPermitted(RestPermissions.EVENT_DEFINITIONS_READ)) {
            return new TagSuggestionsResponse(dbService.suggestTags(query, boundedLimit));
        }

        final var permittedIds = dbService.findPermittedIds(
                id -> isPermitted(RestPermissions.EVENT_DEFINITIONS_READ, id));
        return new TagSuggestionsResponse(dbService.suggestTags(query, boundedLimit, permittedIds));
    }

    public record TagSuggestionsResponse(@JsonProperty("tags") List<String> tags) { }

    private static boolean isFilterFor(String filter, String field) {
        return filter.startsWith(field + ":");
    }

    private static List<String> filterValues(List<String> filters, String field) {
        return filters.stream()
                .filter(f -> f != null && isFilterFor(f, field))
                .map(f -> f.substring(field.length() + 1))
                .filter(v -> !v.isBlank())
                .toList();
    }

    @GET
    @Operation(summary = "List event definitions")
    @Deprecated
    public PaginatedResponse<EventDefinitionDto> list(@Parameter(name = "page") @QueryParam("page") @DefaultValue("1") int page,
                                                      @Parameter(name = "per_page") @QueryParam("per_page") @DefaultValue("50") int perPage,
                                                      @Parameter(name = "query") @QueryParam("query") @DefaultValue("") String query) {
        final Bson dbQuery = dbQueryCreator.createDbQuery(List.of(), query);
        final PaginatedList<EventDefinitionDto> result = dbService.searchPaginated(
                dbQuery,
                event -> isPermitted(RestPermissions.EVENT_DEFINITIONS_READ, event.id()),
                SortOrder.ASCENDING.toBsonSort("title"),
                page,
                perPage);
        final ImmutableMap<String, Object> context = contextService.contextFor(result.delegate());
        return PaginatedResponse.create("event_definitions", result, query, context);
    }

    @GET
    @Path("{definitionId}")
    @Operation(summary = "Get an event definition")
    public EventDefinitionDto get(@Parameter(name = "definitionId") @PathParam("definitionId") @NotBlank String definitionId) {
        checkPermission(RestPermissions.EVENT_DEFINITIONS_READ, definitionId);
        return dbService.get(definitionId)
                .orElseThrow(() -> new NotFoundException("Event definition <" + definitionId + "> doesn't exist"));
    }

    public record EventDefinitionWithContext(@JsonProperty("event_definition") EventDefinitionDto eventDefinition,
                                             @JsonProperty("context") Map<String, Object> context,
                                             @JsonProperty("is_mutable") boolean isMutable) {}

    @GET
    @Path("{definitionId}/with-context")
    @Operation(summary = "Get an event definition")
    public EventDefinitionWithContext getWithContext(@Parameter(name = "definitionId") @PathParam("definitionId") @NotBlank String definitionId) {
        checkPermission(RestPermissions.EVENT_DEFINITIONS_READ, definitionId);
        return dbService.get(definitionId)
                .map(eventDefinition -> new EventDefinitionWithContext(eventDefinition, contextService.contextFor(eventDefinition), dbService.isMutable(eventDefinition)))
                .orElseThrow(() -> new NotFoundException("Event definition <" + definitionId + "> doesn't exist"));
    }

    public record GetByIdRequest(List<String> eventDefinitionIds) {}

    @POST
    @Path("byIds")
    @Operation(summary = "Get multiple event definitions by id")
    @NoAuditEvent("Bulk retrieval, no data is changed.")
    public List<EventDefinitionDto> getById(@Parameter(name = "JSON body") @Valid GetByIdRequest request) {
        final Set<String> permittedIds = request.eventDefinitionIds().stream()
                .filter(id -> isPermitted(RestPermissions.EVENT_DEFINITIONS_READ, id))
                .collect(Collectors.toSet());

        return dbService.getByIds(permittedIds);
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Operation(summary = "Create new event definition")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Event definition created successfully",
                    content = @Content(schema = @Schema(implementation = EventDefinitionDto.class)))
    })
    @AuditEvent(type = EventsAuditEventTypes.EVENT_DEFINITION_CREATE)
    @RequiresPermissions(RestPermissions.EVENT_DEFINITIONS_CREATE)
    public Response create(@Parameter(name = "schedule") @QueryParam("schedule") @DefaultValue("true") boolean schedule,
                           @Parameter(name = "JSON Body") CreateEntityRequest<EventDefinitionDto> createEntityRequest, @Context UserContext userContext) {
        final EventDefinitionDto dto = normalizers.normalize(createEntityRequest.entity());
        checkEventDefinitionPermissions(dto, "create");

        final ValidationResult result = dto.validate(null, eventDefinitionConfiguration, userContext);
        tacticsTechniquesValidator.validate(dto, result);
        if (result.failed()) {
            return Response.status(Response.Status.BAD_REQUEST).entity(result).build();
        }
        final EventDefinitionDto entity;
        try {
            entity = schedule ?
                    eventDefinitionHandler.create(dto, Optional.of(userContext.getUser())) :
                    eventDefinitionHandler.createWithoutSchedule(dto.toBuilder().state(EventDefinition.State.DISABLED).build(), Optional.of(userContext.getUser()));
        } catch (EventDefinitionEnableException e) {
            return Response.status(Response.Status.BAD_REQUEST).entity(e.validationResult()).build();
        }
        recentActivityService.create(entity.id(), GRNTypes.EVENT_DEFINITION, userContext.getUser());
        createEntityRequest.shareRequest().ifPresent(shareRequest -> {
            entitySharesService.updateEntityShares(GRNTypes.EVENT_DEFINITION, entity.id(), shareRequest, userContext.getUser());
        });

        return Response.ok().entity(entity).build();
    }

    @PUT
    @Path("{definitionId}")
    @Operation(summary = "Update existing event definition")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Event definition updated successfully",
                    content = @Content(schema = @Schema(implementation = EventDefinitionDto.class)))
    })
    @AuditEvent(type = EventsAuditEventTypes.EVENT_DEFINITION_UPDATE)
    public Response update(@Parameter(name = "definitionId") @PathParam("definitionId") @NotBlank String definitionId,
                           @Parameter(name = "schedule") @QueryParam("schedule") @DefaultValue("true") boolean schedule,
                           @Parameter(name = "JSON Body") EventDefinitionDto dto,
                           @Context UserContext userContext) {
        checkPermission(RestPermissions.EVENT_DEFINITIONS_EDIT, definitionId);
        dto = normalizers.normalize(dto);
        checkEventDefinitionPermissions(dto, "update");
        EventDefinitionDto oldDto = dbService.get(definitionId)
                .orElseThrow(() -> new NotFoundException("Event definition <" + definitionId + "> doesn't exist"));
        checkProcessorConfig(oldDto, dto);

        final ValidationResult result = dto.validate(oldDto, eventDefinitionConfiguration, userContext);
        tacticsTechniquesValidator.validate(dto, result);
        if (!definitionId.equals(dto.id())) {
            result.addError("id", "Event definition IDs don't match");
        }

        if (result.failed()) {
            return Response.status(Response.Status.BAD_REQUEST).entity(result).build();
        }
        if (NonDeletableSystemScope.NAME.equals(dto.scope())) {
            //never change the state of system definitions, as the state cannot be later on changed in the UI
            dto = dto.toBuilder().build();
        } else {
            dto = dto.toBuilder()
                    .state(schedule ? EventDefinition.State.ENABLED : EventDefinition.State.DISABLED)
                    .build();
        }
        final EventDefinitionDto updated;
        try {
            updated = eventDefinitionHandler.update(dto, schedule);
        } catch (EventDefinitionEnableException e) {
            return Response.status(Response.Status.BAD_REQUEST).entity(e.validationResult()).build();
        }
        recentActivityService.update(definitionId, GRNTypes.EVENT_DEFINITION, userContext.getUser());
        return Response.ok().entity(updated).build();
    }

    @DELETE
    @Path("{definitionId}")
    @Operation(summary = "Delete event definition")
    @AuditEvent(type = EventsAuditEventTypes.EVENT_DEFINITION_DELETE)
    public EventDefinitionDto delete(@Parameter(name = "definitionId") @PathParam("definitionId") @NotBlank String definitionId,
                                     @Context UserContext userContext) {
        checkPermission(RestPermissions.EVENT_DEFINITIONS_DELETE, definitionId);

        final Optional<EventDefinitionDto> eventDefinitionDto = dbService.get(definitionId);
        final String dependencyTitle = eventDefinitionDto.isPresent() ? eventDefinitionDto.get().title() : definitionId;
        final List<EventDefinitionDto> dependentEventDtoList = eventResolver.dependentEvents(definitionId);
        if (!dependentEventDtoList.isEmpty()) {
            final List<String> dependenciesTitles = dependentEventDtoList.stream().map(EventDefinitionDto::title).toList();
            final List<String> dependenciesIds = dependentEventDtoList.stream().map(EventDefinitionDto::id).toList();
            String msg = "Unable to delete event definition <" + dependencyTitle
                    + "> - please remove all references from event definitions: " + StringUtils.join(dependenciesTitles, ",");
            ValidationResult validationResult = new ValidationResult()
                    .addError("dependency", msg)
                    .addContext("dependency_ids", dependenciesIds);
            throw new ValidationFailureException(validationResult, msg);
        }

        eventDefinitionDto.ifPresent(d ->
                recentActivityService.delete(d.id(), GRNTypes.EVENT_DEFINITION, d.title(), userContext.getUser())
        );
        eventDefinitionHandler.delete(definitionId);
        return eventDefinitionDto.orElse(null);
    }

    @POST
    @Path("/bulk_delete")
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed
    @Operation(summary = "Delete multiple event definitions")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Bulk deletion completed",
                    content = @Content(schema = @Schema(implementation = BulkOperationResponse.class)))
    })
    @NoAuditEvent("Audit events triggered manually")
    public BulkOperationResponse bulkDelete(@Parameter(name = "Entities to remove", required = true) final BulkOperationRequest bulkOperationRequest,
                                            @Context UserContext userContext) {
        return bulkDeletionExecutor.executeBulkOperation(bulkOperationRequest,
                userContext,
                new AuditParams(EventsAuditEventTypes.EVENT_DEFINITION_DELETE, "definitionId", EventDefinitionDto.class));

    }

    @PUT
    @Path("{definitionId}/schedule")
    @Consumes(MediaType.WILDCARD)
    @Operation(summary = "Enable event definition")
    @AuditEvent(type = EventsAuditEventTypes.EVENT_DEFINITION_UPDATE)
    public EventDefinitionDto schedule(@Parameter(name = "definitionId") @PathParam("definitionId") @NotBlank String definitionId,
                                       @Context UserContext userContext) {
        checkPermission(RestPermissions.EVENT_DEFINITIONS_EDIT, definitionId);
        final EventDefinitionDto eventDefinitionDto = dbService.get(definitionId).orElseThrow(() ->
                new BadRequestException(f("Unable to find event definition '%s' to enable", definitionId)));
        try {
            eventDefinitionHandler.schedule(definitionId);
        } catch (EventDefinitionEnableException e) {
            throw new BadRequestException(e.getMessage());
        }
        return eventDefinitionDto.toBuilder().state(EventDefinition.State.ENABLED).build();
    }

    @POST
    @Path("/bulk_schedule")
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed
    @Operation(summary = "Enable multiple event definitions")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Bulk enable completed",
                    content = @Content(schema = @Schema(implementation = BulkOperationResponse.class)))
    })
    @NoAuditEvent("Audit events triggered manually")
    public BulkOperationResponse bulkSchedule(@Parameter(name = "Event definitions to enable", required = true) final BulkOperationRequest bulkOperationRequest,
                                              @Context UserContext userContext) {
        return bulkScheduleExecutor.executeBulkOperation(bulkOperationRequest,
                userContext,
                new AuditParams(EventsAuditEventTypes.EVENT_DEFINITION_UPDATE, "definitionId", EventDefinitionDto.class));
    }

    @PUT
    @Path("{definitionId}/unschedule")
    @Consumes(MediaType.WILDCARD)
    @Operation(summary = "Disable event definition")
    @AuditEvent(type = EventsAuditEventTypes.EVENT_DEFINITION_UPDATE)
    public EventDefinitionDto unschedule(@Parameter(name = "definitionId") @PathParam("definitionId") @NotBlank String definitionId,
                                         @Context UserContext userContext) {
        checkPermission(RestPermissions.EVENT_DEFINITIONS_EDIT, definitionId);
        final EventDefinitionDto eventDefinitionDto = dbService.get(definitionId).orElseThrow(() ->
                new BadRequestException(f("Unable to find event definition '%s' to disable", definitionId)));
        eventDefinitionHandler.unschedule(definitionId);
        return eventDefinitionDto.toBuilder().state(EventDefinition.State.DISABLED).build();
    }

    @POST
    @Path("/bulk_unschedule")
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed
    @Operation(summary = "Disable multiple event definitions")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Disable multiple event definitions retrieved successfully",
                    content = @Content(schema = @Schema(implementation = BulkOperationResponse.class)))
    })
    @NoAuditEvent("Audit events triggered manually")
    public BulkOperationResponse bulkUnschedule(@Parameter(name = "Event definitions to disable", required = true) final BulkOperationRequest bulkOperationRequest,
                                                @Context UserContext userContext) {
        return bulkUnscheduleExecutor.executeBulkOperation(bulkOperationRequest,
                userContext,
                new AuditParams(EventsAuditEventTypes.EVENT_DEFINITION_UPDATE, "definitionId", EventDefinitionDto.class));
    }

    @PUT
    @Path("{definitionId}/clear-notification-queue")
    @Consumes(MediaType.WILDCARD)
    @Operation(summary = "Clear queued notifications for event")
    @AuditEvent(type = EventsAuditEventTypes.EVENT_DEFINITION_CLEAR_NOTIFICATION_QUEUE)
    public void clearNotificationQueue(@Parameter(name = "definitionId") @PathParam("definitionId") @NotBlank String definitionId) {
        checkPermission(RestPermissions.EVENT_DEFINITIONS_EDIT, definitionId);
        eventDefinitionHandler.deleteNotificationJobTriggers(definitionId);
    }

    @POST
    @Operation(summary = "Execute event definition")
    @Path("{definitionId}/execute")
    @AuditEvent(type = EventsAuditEventTypes.EVENT_DEFINITION_EXECUTE)
    public void execute(@Parameter(name = "definitionId") @PathParam("definitionId") @NotBlank String definitionId,
                        @Parameter(name = "parameters", required = true) @NotNull EventProcessorParameters parameters) {
        checkPermission(RestPermissions.EVENT_DEFINITIONS_EXECUTE, definitionId);
        if (parameters instanceof EventProcessorParametersWithTimerange.FallbackParameters) {
            throw new BadRequestException("Unknown parameters type");
        }

        try {
            engine.execute(definitionId, parameters);
        } catch (EventProcessorException e) {
            throw new InternalServerErrorException(e.getMessage(), e);
        }
    }

    @POST
    @Operation(summary = "Duplicate an event definition")
    @Path("{definitionId}/duplicate")
    @Consumes(MediaType.WILDCARD)
    @AuditEvent(type = EventsAuditEventTypes.EVENT_DEFINITION_CREATE)
    @RequiresPermissions(RestPermissions.EVENT_DEFINITIONS_CREATE)
    public EventDefinitionDto duplicate(@Parameter(name = "definitionId") @PathParam("definitionId") @NotBlank String definitionId, @Context UserContext userContext) {
        checkPermission(RestPermissions.EVENT_DEFINITIONS_READ, definitionId);
        final EventDefinitionDto eventDefinitionDto = dbService.get(definitionId).orElseThrow(() ->
                new BadRequestException(f("Unable to find event definition '%s' to duplicate", definitionId)));
        checkEventDefinitionPermissions(eventDefinitionDto, "create");

        return eventDefinitionHandler.duplicate(eventDefinitionDto, userContext.getUser());
    }

    @POST
    @Path("/validate")
    @NoAuditEvent("Validation only")
    @Operation(summary = "Validate an event definition")
    @RequiresPermissions(RestPermissions.EVENT_DEFINITIONS_CREATE)
    public ValidationResult validateEventDefinition(@RequestBody(required = true)
                                         @Valid @NotNull EventDefinitionDto unnormalized,
                                     @Context UserContext userContext) {
        // Validate what create and update would store
        final EventDefinitionDto toValidate = normalizers.normalize(unnormalized);
        EventProcessorConfig oldConfig = dbService.get(toValidate.id()).map(EventDefinition::config).orElse(null);
        ValidationResult validationResult = toValidate.config().validate(userContext);
        validationResult.addAll(toValidate.config().validate(userContext, oldConfig, eventDefinitionConfiguration));
        tacticsTechniquesValidator.validate(toValidate, validationResult);
        return validationResult;
    }

    @POST
    @Path("/validate/cron_expression")
    @NoAuditEvent("Validation only")
    @Operation(summary = "Validate a cron expression")
    @RequiresPermissions(RestPermissions.EVENT_DEFINITIONS_READ)
    public CronValidationResponse validateEventDefinitionCronExpression(@RequestBody(required = true)
                                           @Valid @NotNull CronValidationRequest toValidate) {
        try {
            CronUtils.validateExpression(toValidate.expression());
            return new CronValidationResponse(null, CronUtils.describeExpression(toValidate.expression()));
        } catch (IllegalArgumentException e) {
            return new CronValidationResponse(e.getMessage(), null);
        }
    }

    private void checkEventDefinitionPermissions(EventDefinitionDto dto, String action) {
        final Set<String> missingPermissions = dto.requiredPermissions().stream()
                .filter(permission -> !isPermitted(permission))
                .collect(Collectors.toSet());

        if (!missingPermissions.isEmpty()) {
            LOG.info("Not authorized to {} event definition. User <{}> is missing permissions: {}", action, getSubject().getPrincipal(), missingPermissions);
            throw new ForbiddenException("Not authorized");
        }
    }

    /**
     * Check that if this Event Definitions Processor Config is being modified, it is allowed to be.
     *
     * @param oldEventDefinition     - The Existing Event Definition
     * @param updatedEventDefinition - The Event Definition with pending updates
     */
    @VisibleForTesting
    void checkProcessorConfig(EventDefinitionDto oldEventDefinition, EventDefinitionDto updatedEventDefinition) {
        if (!oldEventDefinition.config().isUserPresentable()
                && !oldEventDefinition.config().type().equals(updatedEventDefinition.config().type())) {
            LOG.error("Not allowed to change event definition condition type from <{}> to <{}>.",
                    oldEventDefinition.config().type(), updatedEventDefinition.config().type());
            throw new ForbiddenException("Condition type not changeable");
        }
    }

}
