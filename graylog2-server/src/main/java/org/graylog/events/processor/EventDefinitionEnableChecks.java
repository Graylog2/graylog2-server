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

import jakarta.inject.Inject;
import org.graylog2.plugin.rest.ValidationResult;

import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

public class EventDefinitionEnableChecks {
    private final Set<EventDefinitionEnableCheck> checks;

    @Inject
    public EventDefinitionEnableChecks(Set<EventDefinitionEnableCheck> checks) {
        this.checks = checks;
    }

    public static EventDefinitionEnableChecks none() {
        return new EventDefinitionEnableChecks(Set.of());
    }

    public ValidationResult check(EventDefinitionDto eventDefinition) {
        final ValidationResult result = new ValidationResult();
        for (final EventDefinitionEnableCheck check : checks) {
            result.addAll(check.check(eventDefinition));
        }
        return result;
    }

    public static String message(ValidationResult result) {
        return result.getErrors().values().stream()
                .flatMap(Collection::stream)
                .collect(Collectors.joining(" "));
    }
}
