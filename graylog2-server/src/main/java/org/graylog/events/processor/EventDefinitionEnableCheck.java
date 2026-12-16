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
 * Runs before an event definition becomes enabled. Any error in the result rejects the enable.
 * <p>
 * {@link EventDefinitionHandler} runs the checks before it stores or schedules: on create, on update with scheduling
 * and on schedule, and throws {@link EventDefinitionEnableException} when one fails. The REST API turns that into a
 * 400, a content pack install stores the definition disabled instead of failing.
 * <p>
 * The definition is the one about to be stored or enabled, not necessarily the stored one: on create and on a content
 * pack install it has no id yet; on update it is the request body, carrying the id of the stored definition; on the
 * toggle and the bulk enable it is the stored definition.
 * <p>
 * Register with {@code PluginModule#addEventDefinitionEnableCheck}. Return an empty result for definitions the check
 * does not handle.
 */
public interface EventDefinitionEnableCheck {
    ValidationResult check(EventDefinitionDto eventDefinition);
}
