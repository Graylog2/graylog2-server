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
package org.graylog2.system.drain;

/**
 * An input that accepts messages outside the {@link org.graylog2.shared.inputs.InputRegistry}, e.g. one that a
 * service launches by itself. A draining node stops it together with the inputs in the registry, and counts it as a
 * running input as long as it accepts messages.
 * <p>
 * Bind implementations with {@link org.graylog2.plugin.inject.Graylog2Module#drainableInputBinder()}.
 */
public interface DrainableInput {
    /**
     * Stops the input and keeps it from being launched again. Called once, when the node stops its inputs.
     */
    void stopForDrain();

    /**
     * @return true if the input may still accept messages
     */
    boolean acceptsMessages();
}
