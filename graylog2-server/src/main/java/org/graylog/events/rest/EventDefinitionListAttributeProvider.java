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

import org.graylog2.rest.resources.entities.EntityAttribute;

import java.util.List;

/**
 * Lets a plugin add attributes to the paginated event definitions list, {@code GET /events/definitions/paginated}.
 * <p>
 * Implementations are added to the {@code Set<EventDefinitionListAttributeProvider>} multibinding.
 */
public interface EventDefinitionListAttributeProvider {

    /**
     * The attributes for one page request. A sort needs an {@link EntityAttribute#sortSpec()} and a filter an
     * {@link EntityAttribute#bsonFilterCreator()}, unless they map to a stored field.
     */
    List<EntityAttribute> attributes();
}
