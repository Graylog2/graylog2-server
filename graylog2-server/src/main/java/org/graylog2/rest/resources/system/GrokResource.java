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
package org.graylog2.rest.resources.system;

import com.codahale.metrics.annotation.Timed;
import com.google.common.collect.ImmutableMap;
import io.krakens.grok.api.exception.GrokException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.apache.shiro.authz.annotation.RequiresAuthentication;
import org.graylog2.audit.AuditEventTypes;
import org.graylog2.audit.jersey.AuditEvent;
import org.graylog2.audit.jersey.NoAuditEvent;
import org.graylog2.database.NotFoundException;
import org.graylog2.database.PaginatedList;
import org.graylog2.grok.GrokPattern;
import org.graylog2.grok.GrokPatternService;
import org.graylog2.grok.GrokPatternService.ImportStrategy;
import org.graylog2.grok.PaginatedGrokPatternService;
import org.graylog2.plugin.database.ValidationException;
import org.graylog2.rest.models.PaginatedResponse;
import org.graylog2.rest.models.SortOrder;
import org.graylog2.rest.models.system.grokpattern.requests.GrokPatternTestRequest;
import org.graylog2.rest.models.system.responses.GrokPatternList;
import org.graylog2.rest.resources.tools.GrokPatternTester;
import org.graylog2.search.SearchQuery;
import org.graylog2.search.SearchQueryField;
import org.graylog2.search.SearchQueryParser;
import org.graylog2.shared.rest.PublicCloudAPI;
import org.graylog2.shared.rest.resources.RestResource;
import org.graylog2.shared.security.RestPermissions;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@RequiresAuthentication
@Path("/system/grok")
@Produces("application/json")
@Consumes("application/json")
@PublicCloudAPI
@Tag(name = "System/Grok", description = "Manage grok patterns")
public class GrokResource extends RestResource {
    private static final Pattern GROK_LINE_PATTERN = Pattern.compile("^(\\w+)[ \t]+(.*)$");

    private static final ImmutableMap<String, SearchQueryField> SEARCH_FIELD_MAPPING = ImmutableMap.<String, SearchQueryField>builder()
            .put(GrokPattern.FIELD_NAME, SearchQueryField.create(GrokPattern.FIELD_NAME))
            .put(GrokPattern.FIELD_PATTERN, SearchQueryField.create(GrokPattern.FIELD_PATTERN))
            .build();

    private final GrokPatternService grokPatternService;
    private final SearchQueryParser searchQueryParser;
    private final PaginatedGrokPatternService paginatedGrokPatternService;
    private final GrokPatternTester grokPatternTester;

    @Inject
    public GrokResource(GrokPatternService grokPatternService,
                        PaginatedGrokPatternService paginatedGrokPatternService,
                        GrokPatternTester grokPatternTester) {

        this.paginatedGrokPatternService = paginatedGrokPatternService;
        this.grokPatternTester = grokPatternTester;
        this.grokPatternService = grokPatternService;
        this.searchQueryParser = new SearchQueryParser(GrokPattern.FIELD_NAME, SEARCH_FIELD_MAPPING);
    }

    @GET
    @Timed
    @Deprecated
    @Operation(summary = "Get all existing grok patterns")
    public GrokPatternList listGrokPatterns() {
        checkPermission(RestPermissions.INPUTS_READ);

        return GrokPatternList.create(grokPatternService.loadAll());
    }

    @GET
    @Timed
    @Path("/paginated")
    @Operation(summary = "Get existing grok patterns paged")
    @Produces(MediaType.APPLICATION_JSON)
    public PaginatedResponse<GrokPattern> getPage(@Parameter(name = "page") @QueryParam("page") @DefaultValue("1") int page,
                                                  @Parameter(name = "per_page") @QueryParam("per_page") @DefaultValue("50") int perPage,
                                                  @Parameter(name = "query") @QueryParam("query") @DefaultValue("") String query,
                                                  @Parameter(name = "sort",
                                                            description = "The field to sort the result on",
                                                            required = true,
                                                            schema = @Schema(allowableValues = {"id", "name"}))
                                                  @DefaultValue(GrokPattern.FIELD_NAME) @QueryParam("sort") String sort,
                                                  @Parameter(name = "order", description = "The sort direction",
                                                            schema = @Schema(allowableValues = {"asc", "desc"}))
                                                  @DefaultValue("asc") @QueryParam("order") SortOrder order) {
        checkPermission(RestPermissions.INPUTS_READ);

        SearchQuery searchQuery;
        try {
            searchQuery = searchQueryParser.parse(query);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid argument in search query: " + e.getMessage());
        }
        final PaginatedList<GrokPattern> result = paginatedGrokPatternService
                .findPaginated(searchQuery, page, perPage, sort, order);

        return PaginatedResponse.create("patterns", result);
    }

    @GET
    @Timed
    @Path("/{patternId}")
    @Operation(summary = "Get the existing grok pattern")
    public GrokPattern listPattern(@Parameter(name = "patternId", required = true)
                                   @PathParam("patternId") String patternId) throws NotFoundException {
        checkPermission(RestPermissions.INPUTS_READ);

        return grokPatternService.load(patternId);
    }

    @POST
    @Timed
    @Path("/test")
    @NoAuditEvent("Only used to test pattern.")
    @Operation(summary = "Test pattern with sample data")
    public Response testPattern(@Parameter(name = "pattern", required = true) GrokPatternTestRequest request) {
        if (!isPermitted(RestPermissions.INPUTS_CREATE) && !isPermitted(RestPermissions.INPUTS_EDIT)) {
            throw new ForbiddenException("Not authorized");
        }
        Map<String, Object> result;
        try {
            final GrokPattern pattern = request.grokPattern();
            result = grokPatternTester.match("%{" + pattern.name() + "}", false,
                    Collections.singletonMap(pattern.name(), pattern.pattern()), request.sampleData());
        } catch (IllegalArgumentException e) {
            Map<String, String> error = ImmutableMap.of("message", e.getMessage());

            throw new BadRequestException(Response.status(Response.Status.BAD_REQUEST).entity(error).build());
        }
        return Response.ok(result).build();
    }

    @POST
    @Timed
    @Operation(summary = "Add a new named pattern")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Add a new named pattern retrieved successfully",
                    content = @Content(schema = @Schema(implementation = GrokPattern.class)))
    })
    @AuditEvent(type = AuditEventTypes.GROK_PATTERN_CREATE)
    public Response createPattern(@Parameter(name = "pattern", required = true)
                                  @Valid @NotNull GrokPattern pattern) throws ValidationException {
        checkPermission(RestPermissions.INPUTS_CREATE);

        // remove the ID from the pattern, this is only used to create new patterns
        final GrokPattern newPattern = grokPatternService.save(pattern.toBuilder().id(null).build());

        final URI patternUri = getUriBuilderToSelf().path(GrokResource.class, "listPattern").build(newPattern.id());

        return Response.created(patternUri).entity(newPattern).build();
    }

    @PUT
    @Timed
    @Operation(summary = "Add a list of new patterns")
    @AuditEvent(type = AuditEventTypes.GROK_PATTERN_IMPORT_CREATE)
    public Response bulkUpdatePatterns(@Parameter(name = "patterns", required = true) @NotNull
                                       GrokPatternList patternList,
                                       // deprecated. used to drop all existing patterns before import
                                       @Deprecated @QueryParam("replace") @DefaultValue("false")
                                       boolean deprecatedDropAllExisting,
                                       @Parameter(name = "import-strategy", description = "Strategy to apply when importing.")
                                       @QueryParam("import-strategy")
                                       ImportStrategy importStrategy) throws ValidationException {
        checkPermission(RestPermissions.INPUTS_CREATE);

        try {
            if (!grokPatternService.validateAll(patternList.patterns())) {
                throw new ValidationException("Invalid pattern contained. Did not save any patterns.");
            }
        } catch (GrokException | IllegalArgumentException e) {
            throw new ValidationException("Invalid pattern. Did not save any patterns\n" + e.getMessage());
        }

        ImportStrategy resolvedStrategy = importStrategy != null ? importStrategy :
                deprecatedDropAllExisting ? ImportStrategy.DROP_ALL_EXISTING : ImportStrategy.ABORT_ON_CONFLICT;

        grokPatternService.saveAll(patternList.patterns(), resolvedStrategy);
        return Response.accepted().build();
    }

    @POST
    @Consumes(MediaType.TEXT_PLAIN)
    @Timed
    @Operation(summary = "Add a list of new patterns")
    @AuditEvent(type = AuditEventTypes.GROK_PATTERN_IMPORT_CREATE)
    public Response bulkUpdatePatternsFromTextFile(@Parameter(name = "patterns", required = true) @NotNull InputStream patternsFile,
                                                   // deprecated. used to drop all existing patterns before import
                                                   @Deprecated @QueryParam("replace") @DefaultValue("false")
                                                   boolean deprecatedDropAllExisting,
                                                   @Parameter(name = "import-strategy", description = "Strategy to apply when importing.")
                                                   @QueryParam("import-strategy")
                                                   ImportStrategy importStrategy) throws ValidationException, IOException {
        checkPermission(RestPermissions.INPUTS_CREATE);

        final List<GrokPattern> grokPatterns = readGrokPatterns(patternsFile);

        if (!grokPatterns.isEmpty()) {
            try {
                if (!grokPatternService.validateAll(grokPatterns)) {
                    throw new ValidationException("Invalid pattern contained. Did not save any patterns.");
                }
            } catch (GrokException | IllegalArgumentException e) {
                throw new ValidationException("Invalid pattern. Did not save any patterns\n" + e.getMessage());
            }

            ImportStrategy resolvedStrategy = importStrategy != null ? importStrategy :
                    deprecatedDropAllExisting ? ImportStrategy.DROP_ALL_EXISTING : ImportStrategy.ABORT_ON_CONFLICT;

            grokPatternService.saveAll(grokPatterns, resolvedStrategy);
        }

        return Response.accepted().build();
    }

    private List<GrokPattern> readGrokPatterns(InputStream patternList) throws IOException {
        try (final InputStreamReader inputStreamReader = new InputStreamReader(patternList, StandardCharsets.UTF_8);
             final BufferedReader bufferedReader = new BufferedReader(inputStreamReader)) {
            return bufferedReader.lines()
                    .map(String::trim)
                    .filter(s -> !s.startsWith("#") && !s.isEmpty())
                    .map(GROK_LINE_PATTERN::matcher)
                    .filter(Matcher::matches)
                    .map(matcher -> GrokPattern.create(matcher.group(1), matcher.group(2)))
                    .collect(Collectors.toList());

        }
    }

    @PUT
    @Timed
    @Path("/{patternId}")
    @Operation(summary = "Update an existing pattern")
    @AuditEvent(type = AuditEventTypes.GROK_PATTERN_UPDATE)
    public GrokPattern updatePattern(@Parameter(name = "patternId", required = true)
                                     @PathParam("patternId") String patternId,
                                     @Parameter(name = "pattern", required = true)
                                     GrokPattern pattern) throws ValidationException {
        checkPermission(RestPermissions.INPUTS_EDIT);

        final GrokPattern grokPattern = GrokPattern.builder()
                .id(patternId)
                .name(pattern.name())
                .pattern(pattern.pattern())
                .build();

        return grokPatternService.update(grokPattern);
    }

    @DELETE
    @Timed
    @Path("/{patternId}")
    @Operation(summary = "Remove an existing pattern by id")
    @AuditEvent(type = AuditEventTypes.GROK_PATTERN_DELETE)
    public void removePattern(@Parameter(name = "patternId", required = true) @PathParam("patternId") String patternId) throws NotFoundException {
        checkPermission(RestPermissions.INPUTS_EDIT);

        grokPatternService.load(patternId);
        if (grokPatternService.delete(patternId) == 0) {
            throw new jakarta.ws.rs.NotFoundException("Couldn't remove Grok pattern with ID " + patternId);
        }
    }
}
