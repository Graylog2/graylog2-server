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
package org.graylog2.contentpacks.facades;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.graph.Graph;
import com.google.common.graph.GraphBuilder;
import com.google.common.graph.ImmutableGraph;
import com.google.common.graph.MutableGraph;
import jakarta.inject.Inject;
import org.graylog2.contentpacks.EntityDescriptorIds;
import org.graylog2.contentpacks.exceptions.ContentPackException;
import org.graylog2.contentpacks.exceptions.SkippableEntityException;
import org.graylog2.contentpacks.model.EntityPermissions;
import org.graylog2.contentpacks.model.ModelId;
import org.graylog2.contentpacks.model.ModelType;
import org.graylog2.contentpacks.model.ModelTypes;
import org.graylog2.contentpacks.model.entities.Entity;
import org.graylog2.contentpacks.model.entities.EntityDescriptor;
import org.graylog2.contentpacks.model.entities.EntityExcerpt;
import org.graylog2.contentpacks.model.entities.EntityV1;
import org.graylog2.contentpacks.model.entities.NativeEntity;
import org.graylog2.contentpacks.model.entities.StreamReferenceEntity;
import org.graylog2.contentpacks.model.entities.references.ValueReference;
import org.graylog2.indexer.indexset.IndexSetService;
import org.graylog2.plugin.streams.Stream;
import org.graylog2.shared.security.RestPermissions;
import org.graylog2.shared.users.UserService;
import org.graylog2.streams.FavoriteFieldsService;
import org.graylog2.streams.StreamRuleService;
import org.graylog2.streams.StreamService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class StreamReferenceFacade extends StreamFacade implements UpdatableEntityFacade<Stream>, ReferenceEntityFacade {
    private static final Logger LOG = LoggerFactory.getLogger(StreamReferenceFacade.class);

    public static final ModelType TYPE_V1 = ModelTypes.STREAM_REF_V1;

    private final ObjectMapper objectMapper;
    private final StreamService streamService;

    @Inject
    public StreamReferenceFacade(ObjectMapper objectMapper, StreamService streamService, StreamRuleService streamRuleService,
                                 IndexSetService indexSetService, UserService userService, FavoriteFieldsService favoriteFieldsService) {
        super(objectMapper, streamService, streamRuleService, indexSetService, userService, favoriteFieldsService);
        this.objectMapper = objectMapper;
        this.streamService = streamService;
    }

    @Override
    public Graph<EntityDescriptor> resolveNativeEntity(EntityDescriptor entityDescriptor) {
        final MutableGraph<EntityDescriptor> mutableGraph = GraphBuilder.directed().build();
        mutableGraph.addNode(EntityDescriptor.create(entityDescriptor.id().id(), ModelTypes.STREAM_REF_V1));
        return ImmutableGraph.copyOf(mutableGraph);
    }

    @Override
    public Optional<Entity> exportEntity(EntityDescriptor entityDescriptor, EntityDescriptorIds entityDescriptorIds) {
        final ModelId modelId = entityDescriptor.id();

        // If we are already exporting the actual Stream, we don't need to export the title entity too.
        if (entityDescriptorIds.get(modelId.id(), ModelTypes.STREAM_V1).isPresent()) {
            return Optional.empty();
        }

        try {
            final Stream stream = streamService.load(modelId.id());
            return Optional.of(exportNativeEntity(stream, entityDescriptorIds));
        } catch (Exception e) {
            LOG.debug("Couldn't find stream {}", entityDescriptor, e);
            return Optional.empty();
        }
    }

    @VisibleForTesting
    Entity exportNativeEntity(Stream stream, EntityDescriptorIds entityDescriptorIds) {
        final StreamReferenceEntity streamEntity = StreamReferenceEntity.create(ValueReference.of(stream.getTitle()));

        final JsonNode data = objectMapper.convertValue(streamEntity, JsonNode.class);
        return EntityV1.builder()
                .id(ModelId.of(entityDescriptorIds.getOrThrow(stream.getId(), ModelTypes.STREAM_REF_V1)))
                .type(ModelTypes.STREAM_REF_V1)
                .data(data)
                .build();
    }

    @Override
    public Graph<Entity> resolveForInstallation(Entity entity,
                                                Map<String, ValueReference> parameters,
                                                Map<EntityDescriptor, Entity> entities) {
        if (entity instanceof EntityV1) {
            final MutableGraph<Entity> mutableGraph = GraphBuilder.directed().build();
            mutableGraph.addNode(entity);
            return ImmutableGraph.copyOf(mutableGraph);
        } else {
            throw new IllegalArgumentException("Unsupported entity version: " + entity.getClass());
        }
    }

    @Override
    public Optional<NativeEntity<Stream>> findExisting(Entity entity, Map<String, ValueReference> parameters) {
        if (entity instanceof EntityV1) {
            return findExisting((EntityV1) entity, parameters);
        } else {
            throw new IllegalArgumentException("Unsupported entity version: " + entity.getClass());
        }
    }

    @Override
    public NativeEntity<Stream> createNativeEntity(Entity entity,
                                                   Map<String, ValueReference> parameters,
                                                   Map<EntityDescriptor, Object> nativeEntities,
                                                   String username) {
        if (entity instanceof EntityV1) {
            // A stream reference only points at an existing stream; it can never be created. Reaching this point
            // means the referenced stream is absent (e.g. during a revision upgrade), so skip the reference instead
            // of aborting the whole content pack installation.
            final StreamReferenceEntity streamEntity = objectMapper.convertValue(((EntityV1) entity).data(), StreamReferenceEntity.class);
            final String title = streamEntity.title().asString(parameters);
            LOG.warn("Skipping content pack stream reference: no stream titled <{}> exists on this system", title);
            throw new SkippableEntityException("Stream with title <" + title + "> does not exist!");
        } else {
            throw new IllegalArgumentException("Unsupported entity version: " + entity.getClass());
        }
    }

    private Optional<NativeEntity<Stream>> findExisting(EntityV1 entity, Map<String, ValueReference> parameters) {
        final StreamReferenceEntity streamEntity = objectMapper.convertValue(entity.data(), StreamReferenceEntity.class);
        final String title = streamEntity.title().asString(parameters);
        final List<Stream> streams = streamService.loadAllByTitle(title);
        if (streams.size() == 1) {
            final Stream stream = streams.get(0);
            return Optional.of(NativeEntity.create(entity.id(), stream.getId(), ModelTypes.STREAM_V1, stream.getTitle(), stream));
        } else if (streams.isEmpty()) {
            // The referenced stream does not exist on this system. Skip the reference instead of aborting the whole
            // content pack installation; views that point at it drop the reference during resolution.
            LOG.warn("Skipping content pack stream reference: no stream titled <{}> exists on this system", title);
            throw new SkippableEntityException("Stream with title <" + title + "> does not exist!");
        } else {
            // A duplicate stream title is a genuine, admin-fixable conflict, so it must still abort the install.
            throw new ContentPackException("Multiple Streams with title <" + title + "> exist!");
        }
    }

    @Override
    public Set<EntityExcerpt> listEntityExcerpts() {
        return Set.of();
    }

    public static Entity resolveStreamEntity(String id, Map<EntityDescriptor, Entity> entities) {
        return (Entity) resolveStreamEntityObject(id, entities);
    }

    public static Object resolveStreamEntityObject(String id, Map entities) {
        Object streamEntity = entities.get(EntityDescriptor.create(id, ModelTypes.STREAM_V1));
        if (streamEntity == null) {
            streamEntity = entities.get(EntityDescriptor.create(id, ModelTypes.STREAM_REF_V1));
        }
        return streamEntity;
    }

    public static Optional<String> getStreamEntityId(String id, EntityDescriptorIds entityDescriptorIds) {
        Optional<String> descriptor = entityDescriptorIds.get(id, ModelTypes.STREAM_V1);
        if (descriptor.isEmpty()) {
            descriptor = entityDescriptorIds.get(id, ModelTypes.STREAM_REF_V1);
        }
        return descriptor;
    }

    public static String getStreamEntityIdOrThrow(String id, EntityDescriptorIds entityDescriptorIds) {
        return getStreamEntityId(id, entityDescriptorIds).orElseThrow(() ->
                new ContentPackException("Couldn't find entity " + id + "/" + ModelTypes.STREAM_V1 + " or " + ModelTypes.STREAM_REF_V1));
    }

    @Override
    public Optional<EntityPermissions> getCreatePermissions(Entity entity) {
        return EntityPermissions.of(RestPermissions.STREAMS_CREATE);
    }

    /**
     * Deliberate no-op: a stream reference only points at an existing stream resolved by title.
     * The stream itself is created and maintained outside the content pack (e.g. by the Illuminate
     * bundle installer), so there is no content to update in place on upgrade.
     */
    @Override
    public void updateNativeEntity(Entity entity,
                                   NativeEntity<Stream> existingEntity,
                                   Map<String, ValueReference> parameters,
                                   Map<EntityDescriptor, Object> nativeEntities,
                                   String username) {
    }
}
