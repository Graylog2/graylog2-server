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
package org.graylog2.rest.resources.system.contentpacks.titles;

import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Projections;
import jakarta.inject.Inject;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;
import org.graylog.plugins.views.search.permissions.EntityPermissions;
import org.graylog2.database.MongoConnection;
import org.graylog2.database.dbcatalog.DbEntitiesCatalog;
import org.graylog2.database.dbcatalog.DbEntityCatalogEntry;
import org.graylog2.database.utils.CompositeDisplayFormatter;
import org.graylog2.rest.resources.system.contentpacks.titles.model.EntitiesTitleResponse;
import org.graylog2.rest.resources.system.contentpacks.titles.model.EntityIdentifier;
import org.graylog2.rest.resources.system.contentpacks.titles.model.EntityTitleRequest;
import org.graylog2.rest.resources.system.contentpacks.titles.model.EntityTitleResponse;
import org.graylog2.search.SearchQueryField;
import org.graylog2.shared.security.EntityPermissionsUtils;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static java.util.stream.Collectors.groupingBy;
import static org.graylog2.database.DbEntity.NO_TITLE;
import static org.graylog2.rest.resources.system.contentpacks.titles.model.EntitiesTitleResponse.EMPTY_RESPONSE;
import static org.graylog2.shared.security.EntityPermissionsUtils.ID_FIELD;
import static org.graylog2.users.UserImpl.COLLECTION_NAME;
import static org.graylog2.users.UserImpl.LocalAdminUser.LOCAL_ADMIN_ID;

public class EntityTitleServiceImpl implements EntityTitleService {

    private final MongoConnection mongoConnection;
    private final DbEntitiesCatalog entitiesCatalog;
    private final EntityPermissionsUtils entityPermissionsUtils;

    static final String TITLE_IF_NOT_PERMITTED = "";

    @Inject
    public EntityTitleServiceImpl(final MongoConnection mongoConnection,
                                  final DbEntitiesCatalog entitiesCatalog,
                                  final EntityPermissionsUtils entityPermissionsUtils) {
        this.mongoConnection = mongoConnection;
        this.entitiesCatalog = entitiesCatalog;
        this.entityPermissionsUtils = entityPermissionsUtils;
    }

    @Override
    public EntitiesTitleResponse getTitles(final EntityTitleRequest request, final EntityPermissions permissions) {
        if (request == null || request.entities() == null) {
            return EMPTY_RESPONSE;
        }

        final Map<String, List<EntityIdentifier>> groupedByType = request.entities()
                .stream()
                .collect(groupingBy(EntityIdentifier::type));

        final Optional<EntitiesTitleResponse> entitiesTitleResponse = groupedByType.entrySet()
                .stream()
                .map(entry -> getTitlesForEntitiesFromSingleCollection(permissions, entry.getKey(), entry.getValue()))
                .reduce(EntitiesTitleResponse::merge);

        return entitiesTitleResponse.orElse(EMPTY_RESPONSE);
    }

    private boolean matchesAdminIdAndUsersCollection(final EntityIdentifier entity) {
        return entity.id().equals(LOCAL_ADMIN_ID) && entity.type().equals(COLLECTION_NAME);
    }

    private boolean notMatchesAdminIdAndUsersCollection(final EntityIdentifier entity) {
        return !matchesAdminIdAndUsersCollection(entity);
    }

    private EntitiesTitleResponse getTitlesForEntitiesFromSingleCollection(final EntityPermissions permissions,
                                                                           final String collection,
                                                                           final List<EntityIdentifier> en) {
        final Optional<DbEntityCatalogEntry> dbEntityCatalogEntry = this.entitiesCatalog.getByCollectionName(collection);
        if (dbEntityCatalogEntry.isEmpty() || en.isEmpty()) {
            return EMPTY_RESPONSE;
        }

        boolean adminIdAndUsersCollectionFound = en.stream().anyMatch(this::matchesAdminIdAndUsersCollection);
        List<EntityIdentifier> entities = adminIdAndUsersCollectionFound ? en.stream().filter(this::notMatchesAdminIdAndUsersCollection).toList() : en;

        final Set<EntityTitleResponse> titles = new HashSet<>();
        final Set<String> notPermitted = new HashSet<>();

        if(!entities.isEmpty()) {
            final String titleField = dbEntityCatalogEntry.get().titleField();
            if (titleField.equals(NO_TITLE)) {
                return new EntitiesTitleResponse(
                        entities.stream()
                                .map(e -> new EntityTitleResponse(e.id(), e.type(), NO_TITLE))
                                .collect(Collectors.toSet()),
                        Set.of()
                );
            }

            final String identifierField = entities.getFirst().effectiveIdentifierField();
            final boolean lookupById = ID_FIELD.equals(identifierField);
            // Querying by a field that is not readable would let the caller probe its values, so don't query at all.
            if (lookupById || entityPermissionsUtils.areAllFieldsReadable(collection, List.of(identifierField))) {
                resolveTitles(permissions, dbEntityCatalogEntry.get(), collection, identifierField, entities, titles, notPermitted);
            }
            if (!lookupById) {
                // Lookups by other fields answer "matched but not permitted" and "no match" the same way,
                // so a caller without read permission can't tell which values exist.
                markUnresolvedAsNotPermitted(collection, entities, titles, notPermitted);
            }
        }

        if(adminIdAndUsersCollectionFound) {
            titles.add(new EntityTitleResponse(LOCAL_ADMIN_ID, collection, "Administrator"));
        }

        return new EntitiesTitleResponse(titles, notPermitted);
    }

    private void resolveTitles(final EntityPermissions permissions,
                               final DbEntityCatalogEntry catalogEntry,
                               final String collection,
                               final String identifierField,
                               final List<EntityIdentifier> entities,
                               final Set<EntityTitleResponse> titles,
                               final Set<String> notPermitted) {
        final String titleField = catalogEntry.titleField();
        final MongoCollection<Document> mongoCollection = mongoConnection.getMongoDatabase().getCollection(collection);

        final SearchQueryField.Type identifierType = entities.getFirst().effectiveIdentifierType();
        final Function<String, Object> converter = identifierType.getMongoValueConverter();

        // Maps each queried value back to the ids the caller sent, so only those are ever echoed in the response.
        final Map<Object, Set<String>> requestedIdsByValue = entities.stream()
                .collect(groupingBy(e -> converter.apply(e.id()), Collectors.mapping(EntityIdentifier::id, Collectors.toSet())));

        Bson bsonFilter = Filters.or(
                requestedIdsByValue.keySet().stream()
                        .map(value -> Filters.eq(identifierField, value))
                        .collect(Collectors.toList())
        );

        final List<String> displayFields = entities.getFirst().displayFields();
        final String displayTemplate = entities.getFirst().displayTemplate();
        final boolean useCompositeDisplay = displayFields != null && !displayFields.isEmpty();

        Set<String> projectionFields = new HashSet<>();
        projectionFields.add(ID_FIELD);
        projectionFields.add(identifierField);
        projectionFields.add(titleField);
        if (useCompositeDisplay) {
            projectionFields.addAll(displayFields);
        }

        final FindIterable<Document> documents = mongoCollection
                .find(bsonFilter)
                .projection(Projections.include(projectionFields.toArray(new String[0])));

        documents.forEach(doc -> {
            final Set<String> requestedIds = requestedIdsByValue.get(doc.get(identifierField));
            if (requestedIds == null) {
                // Array fields match on any element, so a document can match without its value being one the caller asked for.
                // Such documents have `requestedIds == null` and are skipped instead of echoing their raw field value.
                return;
            }
            final Object entityId = doc.get(ID_FIELD);

            // Permissions are granted per entity, so check them against the entity's own id, not the identifier field.
            final boolean canReadTitle = checkCanReadTitle(permissions, catalogEntry.readPermission(), idAsString(entityId))
                    && (!useCompositeDisplay || entityPermissionsUtils.areAllFieldsReadable(collection, displayFields));
            final String title;
            if (!canReadTitle) {
                title = TITLE_IF_NOT_PERMITTED;
            } else if (useCompositeDisplay) {
                title = CompositeDisplayFormatter.format(doc, displayFields, displayTemplate);
            } else {
                title = doc.getString(titleField);
            }
            requestedIds.forEach(requestedId -> {
                titles.add(new EntityTitleResponse(requestedId, collection, title));
                if (!canReadTitle) {
                    notPermitted.add(requestedId);
                }
            });
        });
    }

    private static void markUnresolvedAsNotPermitted(final String collection,
                                                     final List<EntityIdentifier> entities,
                                                     final Set<EntityTitleResponse> titles,
                                                     final Set<String> notPermitted) {
        final Set<String> resolvedIds = titles.stream()
                .map(EntityTitleResponse::id)
                .filter(id -> !notPermitted.contains(id))
                .collect(Collectors.toSet());
        entities.stream()
                .map(EntityIdentifier::id)
                .filter(id -> !resolvedIds.contains(id))
                .forEach(id -> {
                    titles.add(new EntityTitleResponse(id, collection, TITLE_IF_NOT_PERMITTED));
                    notPermitted.add(id);
                });
    }

    private static String idAsString(final Object id) {
        return id instanceof ObjectId objectId ? objectId.toHexString() : id.toString();
    }

    private boolean checkCanReadTitle(final EntityPermissions permissions,
                                      final String readPermission,
                                      final String idAsString) {
        return permissions.canReadTitle(readPermission, idAsString);
    }
}
