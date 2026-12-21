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
package org.graylog.events.processor;

import com.google.errorprone.annotations.MustBeClosed;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.model.Accumulators;
import com.mongodb.client.model.Aggregates;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Projections;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.Updates;
import jakarta.annotation.Nullable;
import jakarta.inject.Inject;
import jakarta.validation.constraints.NotNull;
import org.apache.commons.lang3.StringUtils;
import org.bson.BsonDocument;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;
import org.graylog.events.notifications.EventNotificationConfig;
import org.graylog.events.processor.aggregation.AggregationEventProcessorConfig;
import org.graylog.plugins.views.search.searchfilters.db.SearchFiltersReFetcher;
import org.graylog.plugins.views.search.searchfilters.model.UsedSearchFilter;
import org.graylog.security.entities.EntityRegistrar;
import org.graylog2.database.MongoCollection;
import org.graylog2.database.MongoCollections;
import org.graylog2.database.PaginatedList;
import org.graylog2.database.entities.DefaultEntityScope;
import org.graylog2.database.entities.EntityScopeService;
import org.graylog2.database.entities.NonDeletableSystemScope;
import org.graylog2.database.entities.ScopedEntity;
import org.graylog2.database.filtering.DbSortResolver;
import org.graylog2.database.pagination.MongoPaginationHelper;
import org.graylog2.database.utils.MongoUtils;
import org.graylog2.database.utils.ScopedEntityMongoUtils;
import org.graylog2.plugin.database.users.User;
import org.graylog2.search.SearchQuery;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.mongodb.client.model.Filters.elemMatch;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Updates.set;
import static org.graylog.events.processor.EventDefinitionDto.FIELD_TITLE;
import static org.graylog2.database.utils.MongoUtils.idEq;
import static org.graylog2.database.utils.MongoUtils.stream;

public class DBEventDefinitionService {
    private static final Logger LOG = LoggerFactory.getLogger(DBEventDefinitionService.class);

    public static final String COLLECTION_NAME = "event_definitions";
    public static final String SYSTEM_NOTIFICATION_EVENT_DEFINITION = "System notification events";

    private static final String ILLUMINATE_SCOPE_NAME = "ILLUMINATE";

    private final MongoCollection<EventDefinitionDto> collection;
    private final com.mongodb.client.MongoCollection<Document> documentCollection;
    private final MongoUtils<EventDefinitionDto> mongoUtils;
    private final ScopedEntityMongoUtils<EventDefinitionDto> scopedEntityMongoUtils;
    private final MongoPaginationHelper<EventDefinitionDto> paginationHelper;
    private final DBEventProcessorStateService stateService;
    private final EntityRegistrar entityRegistrar;
    private final SearchFiltersReFetcher searchFiltersRefetcher;

    @Inject
    public DBEventDefinitionService(MongoCollections mongoCollections,
                                    DBEventProcessorStateService stateService,
                                    EntityRegistrar entityRegistrar,
                                    EntityScopeService entityScopeService,
                                    SearchFiltersReFetcher searchFiltersRefetcher) {
        this.collection = mongoCollections.collection(COLLECTION_NAME, EventDefinitionDto.class);
        this.documentCollection = mongoCollections.nonEntityCollection(COLLECTION_NAME, Document.class);
        this.mongoUtils = mongoCollections.utils(collection);
        this.scopedEntityMongoUtils = mongoCollections.scopedEntityUtils(collection, entityScopeService);
        this.paginationHelper = mongoCollections.paginationHelper(collection);
        this.stateService = stateService;
        this.entityRegistrar = entityRegistrar;
        this.searchFiltersRefetcher = searchFiltersRefetcher;
    }

    /**
     * Filter matching event definitions that declare at least one MITRE tactic/technique. Uses the
     * {@code field.0} existence idiom (cheaper and more index-friendly than a {@code $size} check)
     * to mean "the array is non-empty".
     */
    public static Bson hasTacticsTechniquesFilter() {
        return Filters.exists(EventDefinitionDto.FIELD_TACTICS_TECHNIQUES + ".0");
    }

    public long count(Bson query) {
        return collection.countDocuments(query);
    }

    public PaginatedList<EventDefinitionDto> searchPaginated(SearchQuery query, Predicate<EventDefinitionDto> filter,
                                                             Bson sort, int page, int perPage) {
        return searchPaginated(query.toBson(), filter, sort, page, perPage);
    }

    public PaginatedList<EventDefinitionDto> searchPaginated(Bson dbQuery, Predicate<EventDefinitionDto> filter,
                                                             Bson sort, int page, int perPage) {
        return findPaginated(dbQuery, filter, new DbSortResolver.ResolvedSort(List.of(), sort, List.of()), page, perPage);
    }

    /** Pages like {@link #searchPaginated(Bson, Predicate, Bson, int, int)}, for a sort that may need pipeline stages. */
    public PaginatedList<EventDefinitionDto> findPaginated(Bson dbQuery, Predicate<EventDefinitionDto> filter,
                                                           DbSortResolver.ResolvedSort sort, int page, int perPage) {
        final MongoPaginationHelper<EventDefinitionDto> helper = paginationHelper.filter(dbQuery)
                .includeSourceMetadata(true)
                .pipeline(sort.preSortStages())
                .sort(withDeterministicOrder(sort.sort()))
                .postSortPipeline(sort.postSortStages())
                .perPage(perPage);
        final PaginatedList<EventDefinitionDto> list = filter == null ? helper.page(page) : helper.page(page, filter);
        return new PaginatedList<>(
                list.stream()
                        .map(this::getEventDefinitionWithRefetchedFilters)
                        .collect(Collectors.toList()),
                list.pagination().total(),
                page,
                perPage
        );
    }

    /** Equal sort keys are ordered by {@code _id}, because each page is its own query and MongoDB fixes no order for them. */
    private static Bson withDeterministicOrder(Bson sort) {
        final BsonDocument keys = sort.toBsonDocument(BsonDocument.class, MongoClientSettings.getDefaultCodecRegistry());
        return keys.containsKey("_id") ? sort : Sorts.orderBy(sort, Sorts.ascending("_id"));
    }

    public EventDefinitionDto saveWithOwnership(EventDefinitionDto eventDefinitionDto, User user) {
        final EventDefinitionDto dto = save(eventDefinitionDto);
        entityRegistrar.registerNewEventDefinition(dto.id(), user);
        return dto;
    }

    public EventDefinitionDto save(final EventDefinitionDto entity) {
        return save(entity, true);
    }

    /**
     * Save an event definition, optionally bypassing the scope mutability check.
     *
     * <p>Passing {@code checkMutability = false} is intended only for system-driven writes such as
     * Illuminate content-pack upgrades, which must rewrite the content of immutable Illuminate-scoped
     * definitions in place (to preserve their IDs). Never pass {@code false} for user-initiated API requests.</p>
     */
    public EventDefinitionDto save(final EventDefinitionDto entity, final boolean checkMutability) {
        EventDefinitionDto enrichedWithUpdateDate = entity
                .toBuilder()
                .updatedAt(DateTime.now(DateTimeZone.UTC))
                .eventSummaryTemplate(StringUtils.trimToNull(entity.eventSummaryTemplate()))
                .build();
        if (enrichedWithUpdateDate.id() == null) {
            final String id = scopedEntityMongoUtils.create(enrichedWithUpdateDate);
            enrichedWithUpdateDate = enrichedWithUpdateDate.toBuilder().id(id).build();
        } else if (checkMutability) {
            scopedEntityMongoUtils.update(enrichedWithUpdateDate);
        } else {
            scopedEntityMongoUtils.forceUpdate(enrichedWithUpdateDate);
        }
        return getEventDefinitionWithRefetchedFilters(enrichedWithUpdateDate);
    }

    public Optional<EventDefinitionDto> get(String id) {
        return mongoUtils.getById(id).map(this::getEventDefinitionWithRefetchedFilters);
    }

    private EventDefinitionDto getEventDefinitionWithRefetchedFilters(final EventDefinitionDto eventDefinition) {
        final EventProcessorConfig config = eventDefinition.config();
        if (searchFiltersRefetcher.turnedOn() && config instanceof SearchFilterableConfig) {
            final List<UsedSearchFilter> filters = ((SearchFilterableConfig) config).filters();
            final EventProcessorConfig updatedConfig = config.updateFilters(searchFiltersRefetcher.reFetch(filters));
            if (updatedConfig == null) {
                return eventDefinition;
            }
            return eventDefinition.toBuilder().config(updatedConfig).build();
        }
        return eventDefinition;
    }

    public void updateMatchedAt(String id, DateTime timeStamp) {
        collection.findOneAndUpdate(idEq(id), set(EventDefinitionDto.FIELD_MATCHED_AT, timeStamp));
    }

    public void updateState(String id, EventDefinition.State state) {
        // Strictly enabling/disabling event definitions does not require a scope check
        collection.findOneAndUpdate(idEq(id), set(EventDefinitionDto.FIELD_STATE, state));
    }

    public int delete(String id) {
        return scopedEntityMongoUtils.deleteById(id) ? 1 : 0;
    }

    public void forceDelete(String id) {
        scopedEntityMongoUtils.forceDelete(id);
    }

    public long deleteUnregister(String id) {
        // Must ensure deletability and mutability before deleting, so that de-registration is only performed if entity exists
        // and is not mutable.
        final EventDefinitionDto dto = get(id).orElseThrow(() -> new IllegalArgumentException("Event Definition not found."));
        scopedEntityMongoUtils.ensureDeletability(dto);
        scopedEntityMongoUtils.ensureMutability(dto);

        // We've checked that the event definition can be deleted above, so we can safely call forceDelete here.
        return doDeleteUnregister(id, () -> scopedEntityMongoUtils.forceDelete(id));
    }

    public long deleteUnregisterImmutable(String id) {
        return doDeleteUnregister(id, () -> scopedEntityMongoUtils.forceDelete(id));
    }

    private long doDeleteUnregister(String id, Supplier<Long> deleteSupplier) {
        // Deregister event definition.
        try {
            stateService.deleteByEventDefinitionId(id);
        } catch (Exception e) {
            LOG.error("Couldn't delete event processor state for <{}>", id, e);
        }
        entityRegistrar.unregisterEventDefinition(id);
        return deleteSupplier.get();
    }

    /**
     * Returns the stream of event definitions that is using the given notification ID.
     *
     * @param notificationId the notification ID
     * @return stream of the event definitions with the given notification ID
     */
    @MustBeClosed
    public Stream<EventDefinitionDto> streamByNotificationId(String notificationId) {
        final String field = String.format(Locale.US, "%s.%s",
                EventDefinitionDto.FIELD_NOTIFICATIONS,
                EventNotificationConfig.FIELD_NOTIFICATION_ID);
        return stream(collection.find(eq(field, notificationId)));
    }

    /**
     * Returns the stream of system event definitions
     *
     * @return stream of the matching event definitions
     */
    @MustBeClosed
    public Stream<EventDefinitionDto> streamSystemEventDefinitions() {
        return stream(collection.find(
                Filters.or(
                        eq(FIELD_TITLE, SYSTEM_NOTIFICATION_EVENT_DEFINITION),
                        eq(ScopedEntity.FIELD_SCOPE, NonDeletableSystemScope.NAME))));
    }

    /**
     * Returns the stream of event definitions that contain the given value in the specified array field.
     */
    @NotNull
    @MustBeClosed
    public Stream<EventDefinitionDto> streamByArrayValue(String arrayField, String field, String value) {
        return stream(collection.find(elemMatch(arrayField, eq(field, value))));
    }

    public boolean isMutable(EventDefinitionDto eventDefinition) {
        return scopedEntityMongoUtils.isMutable(eventDefinition);
    }

    @MustBeClosed
    public Stream<EventDefinitionDto> streamAll() {
        return stream(collection.find());
    }

    public List<EventDefinitionDto> getByIds(Collection<String> ids) {
        try (final var stream = stream(collection.find(MongoUtils.stringIdsIn(ids)))) {
            return stream
                    .map(this::getEventDefinitionWithRefetchedFilters)
                    .toList();
        }
    }

    /**
     * Stream event definitions by using the provided query. Use judiciously!
     *
     * @param query The query
     * @return Stream of all found event definitions
     */
    @MustBeClosed
    public Stream<EventDefinitionDto> streamByQuery(Bson query) {
        return stream(collection.find(query));
    }

    /**
     * Remove event procedures from all event definitions that reference it.
     *
     * @param procedureId The event procedure ID
     */
    public void removeEventProcedureFromAll(String procedureId) {
        collection.updateMany(
                Filters.eq(EventDefinitionDto.FIELD_EVENT_PROCEDURE, procedureId),
                Updates.unset(EventDefinitionDto.FIELD_EVENT_PROCEDURE));
    }

    /**
     * Returns distinct tag values across all event definitions, optionally narrowed by a
     * case-insensitive substring match. The match is substring (not prefix) to stay consistent
     * with other filter dropdowns in the product, which all behave like "contains".
     */
    public List<String> suggestTags(@Nullable String query, int limit) {
        return runTagAggregation(query, limit, null);
    }

    /**
     * Returns distinct tag values across the event definitions identified by {@code permittedIds},
     * optionally narrowed by a case-insensitive substring match. Use this overload when the caller
     * does not have unrestricted read; pre-enumerate the IDs via {@link #findPermittedIds}.
     */
    public List<String> suggestTags(@Nullable String query, int limit, List<ObjectId> permittedIds) {
        if (permittedIds.isEmpty()) {
            return List.of();
        }
        return runTagAggregation(query, limit, Filters.in("_id", permittedIds));
    }

    private List<String> runTagAggregation(@Nullable String query, int limit, @Nullable Bson permissionMatch) {
        if (limit <= 0) {
            return List.of();
        }
        final List<Bson> pipeline = new ArrayList<>();
        if (permissionMatch != null) {
            pipeline.add(Aggregates.match(permissionMatch));
        }
        pipeline.add(Aggregates.unwind("$" + EventDefinitionDto.FIELD_TAGS));
         if (query != null && !query.isBlank()) {
            // Stored tags are already lowercased via TagNormalizer, so an unanchored regex
            // against the lowercased query is sufficient — no need for the case-insensitive flag.
            final String pattern = Pattern.quote(query.toLowerCase(Locale.ROOT));
            pipeline.add(Aggregates.match(Filters.regex(EventDefinitionDto.FIELD_TAGS, pattern)));
        }
        pipeline.add(Aggregates.group("$" + EventDefinitionDto.FIELD_TAGS));
        pipeline.add(Aggregates.sort(Sorts.ascending("_id")));
        pipeline.add(Aggregates.limit(limit));

        final List<String> result = new ArrayList<>();
        try (var cursor = collection.aggregate(pipeline, Document.class).cursor()) {
            while (cursor.hasNext()) {
                result.add(cursor.next().getString("_id"));
            }
        }
        return result;
    }

    /**
     * Returns the IDs of event definitions that pass {@code idIsPermitted}. Projects only {@code _id}
     * to keep the wire payload small.
     *
     * <p><b>Cost:</b> O(N) over the full event-definitions collection per call. Only invoke this
     * after confirming the caller lacks unrestricted read; do not use it for users that already
     * hold {@code EVENT_DEFINITIONS_READ}.
     */
    public List<ObjectId> findPermittedIds(Predicate<String> idIsPermitted) {
        final List<ObjectId> permitted = new ArrayList<>();
        try (var cursor = documentCollection.find()
                                            .projection(Projections.include("_id"))
                                            .cursor()) {
            while (cursor.hasNext()) {
                final ObjectId id = cursor.next().getObjectId("_id");
                if (idIsPermitted.test(id.toHexString())) {
                    permitted.add(id);
                }
            }
        }
        return permitted;
    }

    /**
     * @return a map with counts of event definitions grouped by source (Illuminate vs user-created), plus usage
     * counts for user-created event definitions.
     */
    public Map<String, Long> countBySource() {
        final Bson userEventDefinitions = Filters.eq(ScopedEntity.FIELD_SCOPE, DefaultEntityScope.NAME);
        final Map<String, Long> counts = new HashMap<>();

        counts.put("illuminate_event_definitions", collection.countDocuments(
                Filters.eq(ScopedEntity.FIELD_SCOPE, ILLUMINATE_SCOPE_NAME)
        ));
        counts.put("user_event_definitions", collection.countDocuments(userEventDefinitions));
        counts.put("user_event_definitions_with_tags", collection.countDocuments(
                Filters.and(userEventDefinitions, Filters.exists(EventDefinitionDto.FIELD_TAGS + ".0"))
        ));
        counts.put("user_event_definitions_with_mitre", collection.countDocuments(
                Filters.and(userEventDefinitions, hasTacticsTechniquesFilter())
        ));
        counts.put("user_event_definitions_unique_tags", (long) documentCollection
                .distinct(EventDefinitionDto.FIELD_TAGS, userEventDefinitions, String.class)
                .into(new ArrayList<>())
                .size());
        counts.putAll(countUserEventDefinitionsByType(userEventDefinitions));

        return counts;
    }

    private Map<String, Long> countUserEventDefinitionsByType(Bson userEventDefinitions) {
        final String typeField = EventDefinitionDto.FIELD_CONFIG + ".type";
        final Map<String, Long> counts = new HashMap<>();

        documentCollection.aggregate(List.of(
                Aggregates.match(userEventDefinitions),
                Aggregates.group("$" + typeField, Accumulators.sum("count", 1L))
        )).forEach(result -> {
            final String type = result.getString("_id");
            if (type == null) {
                return;
            }
            if (AggregationEventProcessorConfig.TYPE_NAME.equals(type)) {
                // Filter and Aggregation share a type; without series the processor only runs the filter search.
                final long total = result.get("count", Number.class).longValue();
                final long aggregations = collection.countDocuments(Filters.and(
                        userEventDefinitions,
                        Filters.eq(typeField, type),
                        Filters.exists(EventDefinitionDto.FIELD_CONFIG + ".series.0")
                ));
                counts.put("user_event_definitions_type_filter", total - aggregations);
                counts.put("user_event_definitions_type_aggregation", aggregations);
            } else {
                counts.put("user_event_definitions_type_" + type, result.get("count", Number.class).longValue());
            }
        });

        return counts;
    }
}
