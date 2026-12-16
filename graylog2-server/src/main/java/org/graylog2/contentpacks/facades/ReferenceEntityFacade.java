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

/**
 * Marker interface for facades of reference entities, such as {@code stream_title}. A reference entity only points
 * at an existing entity by a natural key like its title. The content pack never creates or owns that entity, so the
 * facade resolves it through {@link EntityFacade#findExisting} and cannot create it.
 *
 * <p>During a content pack upgrade ({@link org.graylog2.contentpacks.ContentPackService#upgradeContentPack}), a
 * reference that can't be matched to the old installation by its content pack entity ID, or whose old target no longer
 * exists, is resolved again through {@code findExisting}. Other entity types are created fresh in that case.</p>
 */
public interface ReferenceEntityFacade {
}
