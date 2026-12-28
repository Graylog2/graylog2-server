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

import org.graylog2.plugin.rest.ValidationResult;

/**
 * Thrown by {@link EventDefinitionHandler} when an {@link EventDefinitionEnableCheck} rejects a definition that is about
 * to become enabled. The message is every error joined into one sentence; the result keeps them per field.
 */
public class EventDefinitionEnableException extends RuntimeException {
    private final ValidationResult validationResult;

    public EventDefinitionEnableException(ValidationResult validationResult) {
        super(EventDefinitionEnableChecks.message(validationResult));
        this.validationResult = validationResult;
    }

    public ValidationResult validationResult() {
        return validationResult;
    }
}
