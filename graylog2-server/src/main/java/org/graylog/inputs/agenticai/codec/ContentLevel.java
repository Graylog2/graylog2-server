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
package org.graylog.inputs.agenticai.codec;

import jakarta.annotation.Nullable;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.graylog.inputs.agenticai.codec.ContentAttributes.CONVERSATION;
import static org.graylog.inputs.agenticai.codec.ContentAttributes.CONVERSATION_PREFIXES;
import static org.graylog.inputs.agenticai.codec.ContentAttributes.ERRORS;
import static org.graylog.inputs.agenticai.codec.ContentAttributes.TOOL_ARGUMENTS;
import static org.graylog.inputs.agenticai.codec.ContentAttributes.TOOL_OUTPUT;
import static org.graylog.inputs.agenticai.codec.ContentAttributes.union;

/**
 * How much of the agents' content the input keeps.
 */
public enum ContentLevel {
    /**
     * Keeps every attribute.
     */
    ALL("all", "Keep everything", Set.of(), Set.of(), false),
    /**
     * Drops prompts, responses, tool output and the contents of written files, keeps the tool calls that security
     * detections match on.
     */
    TOOL_CALLS("tool_calls", "Tool calls only", union(CONVERSATION, TOOL_OUTPUT),
            CONVERSATION_PREFIXES, true),
    /**
     * Drops all content, tool arguments and error messages included.
     */
    METADATA("metadata", "Metadata only", union(CONVERSATION, TOOL_OUTPUT, TOOL_ARGUMENTS, ERRORS),
            CONVERSATION_PREFIXES, true);

    public static final ContentLevel DEFAULT = TOOL_CALLS;

    private final String value;
    private final String humanName;
    private final Set<String> droppedAttributes;
    private final Set<String> droppedAttributePrefixes;
    private final boolean dropsStructuredBody;

    ContentLevel(String value, String humanName, Set<String> droppedAttributes, Set<String> droppedAttributePrefixes,
                 boolean dropsStructuredBody) {
        this.value = value;
        this.humanName = humanName;
        this.droppedAttributes = droppedAttributes;
        this.droppedAttributePrefixes = droppedAttributePrefixes;
        this.dropsStructuredBody = dropsStructuredBody;
    }

    /**
     * The configuration value.
     */
    public String value() {
        return value;
    }

    /**
     * The log record attribute keys this level drops.
     */
    public Set<String> droppedAttributes() {
        return droppedAttributes;
    }

    /**
     * Whether this level drops the log record attribute with the given key: one of the {@link #droppedAttributes()}
     * or a key that starts with one of the dropped prefixes.
     */
    public boolean dropsAttribute(String key) {
        return droppedAttributes.contains(key) || droppedAttributePrefixes.stream().anyMatch(key::startsWith);
    }

    /**
     * Whether this level keeps tool calls, without file contents, while it drops the rest of the content.
     */
    public boolean keepsToolCalls() {
        return this == TOOL_CALLS;
    }

    /**
     * Whether this level drops a map or array log body. The GenAI semantic conventions put message content there.
     */
    public boolean dropsStructuredBody() {
        return dropsStructuredBody;
    }

    /**
     * The level for a configuration value: the default when unset, and the strictest level for an unknown value.
     */
    public static ContentLevel fromValue(@Nullable String value) {
        if (value == null) {
            return DEFAULT;
        }
        return Arrays.stream(values())
                .filter(level -> level.value.equals(value))
                .findFirst()
                .orElse(METADATA);
    }

    /**
     * The dropdown choices, in order.
     */
    public static Map<String, String> choices() {
        final Map<String, String> choices = new LinkedHashMap<>();
        for (final ContentLevel level : values()) {
            choices.put(level.value, level.humanName);
        }
        return choices;
    }
}
