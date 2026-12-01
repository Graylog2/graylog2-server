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
package org.graylog2.configuration;

import com.google.common.collect.ImmutableMap;

import java.util.Map;

/**
 * Cluster configuration of the welcome page.
 *
 * @param disableMetrics whether the metrics widgets are hidden
 * @param emptyStates    markdown shown by welcome page widgets without results, keyed by the title of the widget
 */
public record WelcomePageConfiguration(boolean disableMetrics, Map<String, String> emptyStates) {
    public static final WelcomePageConfiguration DEFAULT = new WelcomePageConfiguration(false, Map.of());

    public WelcomePageConfiguration {
        // Configurations stored before empty states existed do not have them.
        emptyStates = emptyStates == null ? Map.of() : ImmutableMap.copyOf(emptyStates);
    }
}
