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
package org.graylog2.inputs;

import org.graylog2.plugin.inputs.MessageInput;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

import static java.util.Objects.requireNonNull;

/**
 * Helpers to apply an input type's configuration defaults to input configurations.
 */
public final class InputConfigDefaults {
    private static final Logger LOG = LoggerFactory.getLogger(InputConfigDefaults.class);

    private InputConfigDefaults() {
    }

    /**
     * Applies the input type's defaults for persisted inputs to the configuration of a persisted input.
     * <p>
     * A failing input type doesn't fail the read: the error is logged, and the given configuration is returned.
     * This keeps one broken input type from failing reads of all other inputs.
     *
     * @param inputConfig   the configuration of the input's type
     * @param inputId       the input's ID, used for logging
     * @param inputType     the input's type, used for logging
     * @param configuration the persisted configuration of the input, is not modified
     * @return the given configuration if nothing was added, a mutable copy with the defaults otherwise
     * @see MessageInput.Config#withStoredInputDefaults(Map)
     */
    public static Map<String, Object> withStoredInputDefaults(MessageInput.Config inputConfig,
                                                              String inputId,
                                                              String inputType,
                                                              Map<String, Object> configuration) {
        final Map<String, Object> newConfig;
        try {
            newConfig = requireNonNull(inputConfig.withStoredInputDefaults(configuration),
                    "withStoredInputDefaults() must not return null");
        } catch (RuntimeException e) {
            LOG.warn("Failed to apply stored input defaults to input <{}> of type <{}>", inputId, inputType, e);
            return configuration;
        }
        // Callers (e.g., migrations) modify the returned configuration, so it must be mutable.
        return newConfig == configuration ? configuration : new HashMap<>(newConfig);
    }
}
