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

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.opentelemetry.proto.common.v1.AnyValue;
import io.opentelemetry.proto.common.v1.ArrayValue;
import io.opentelemetry.proto.common.v1.KeyValue;
import io.opentelemetry.proto.common.v1.KeyValueList;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static io.opentelemetry.proto.common.v1.AnyValue.ValueCase.ARRAY_VALUE;
import static io.opentelemetry.proto.common.v1.AnyValue.ValueCase.KVLIST_VALUE;
import static io.opentelemetry.proto.common.v1.AnyValue.ValueCase.STRING_VALUE;

/**
 * Keeps the tool calls of agent content and removes the rest, for the "Tool calls only" content level.
 * <p>
 * GenAI messages, in the log body of the GenAI events ({@code gen_ai.assistant.message}, {@code gen_ai.choice}) or in
 * the {@code gen_ai.input.messages} and {@code gen_ai.output.messages} attributes, are reduced to their structure and
 * tool calls: an allowlist keeps the keys that describe a message or a tool call and drops everything else, text
 * included. Tool arguments lose the keys that hold the contents of the files an agent writes or edits.
 */
final class ToolCallContent {
    private static final String ARGUMENTS = "arguments";
    private static final String TOOL_CALLS = "tool_calls";
    private static final String TYPE = "type";
    private static final String TOOL_CALL_TYPE = "tool_call";

    /**
     * Keys of GenAI messages and tool calls that hold a scalar, e.g. a role or a tool name, but no content.
     */
    private static final Set<String> SCALAR_KEYS = Set.of("role", "index", "finish_reason", "id", TYPE, "name");

    /**
     * Keys of GenAI messages and tool calls that nest a message, a tool call or a list of them.
     */
    private static final Set<String> CONTAINER_KEYS = Set.of("message", TOOL_CALLS, "function", "parts");

    /**
     * Keys of tool arguments that hold file contents, e.g. of Claude Code's Write, Edit and NotebookEdit tools and
     * GitHub Copilot's file tools.
     */
    static final Set<String> FILE_CONTENT_KEYS = Set.of(
            "content",
            "old_string",
            "new_string",
            "oldString",
            "newString",
            "new_source");

    private final ObjectMapper objectMapper;

    ToolCallContent(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Reduces GenAI messages to their tool calls.
     *
     * @return the reduced messages, or empty if they hold no tool call
     */
    Optional<AnyValue> keepToolCalls(AnyValue messages) {
        if (!isStructured(messages)) {
            return Optional.empty();
        }
        final AnyValue reduced = keepStructure(messages);
        return containsToolCall(reduced) ? Optional.of(reduced) : Optional.empty();
    }

    /**
     * Removes file contents from tool arguments, which are either structured or a JSON string. Any other string is
     * returned unchanged.
     */
    AnyValue removeFileContent(AnyValue arguments) {
        return switch (arguments.getValueCase()) {
            case KVLIST_VALUE -> kvList(arguments.getKvlistValue().getValuesList().stream()
                    .filter(keyValue -> !FILE_CONTENT_KEYS.contains(keyValue.getKey()))
                    .map(keyValue -> keyValue.toBuilder().setValue(removeFileContent(keyValue.getValue())).build())
                    .toList());
            case ARRAY_VALUE -> array(arguments.getArrayValue().getValuesList().stream()
                    .map(this::removeFileContent)
                    .toList());
            case STRING_VALUE -> removeFileContent(arguments.getStringValue())
                    .map(json -> AnyValue.newBuilder().setStringValue(json).build())
                    .orElse(arguments);
            default -> arguments;
        };
    }

    private Optional<String> removeFileContent(String arguments) {
        final JsonNode json;
        try {
            json = objectMapper.readTree(arguments);
        } catch (JsonProcessingException e) {
            return Optional.empty();
        }
        if (json == null || !removeFileContent(json)) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.writeValueAsString(json));
        } catch (JsonProcessingException e) {
            return Optional.empty();
        }
    }

    /**
     * @return whether anything was removed
     */
    private static boolean removeFileContent(JsonNode json) {
        boolean removed = false;
        if (json instanceof ObjectNode object) {
            for (String key : FILE_CONTENT_KEYS) {
                removed |= object.remove(key) != null;
            }
        }
        for (JsonNode child : json) {
            removed |= removeFileContent(child);
        }
        return removed;
    }

    private AnyValue keepStructure(AnyValue value) {
        return switch (value.getValueCase()) {
            case KVLIST_VALUE -> kvList(value.getKvlistValue().getValuesList().stream()
                    .filter(this::isStructureKey)
                    .map(keyValue -> keyValue.toBuilder().setValue(ARGUMENTS.equals(keyValue.getKey())
                            ? removeFileContent(keyValue.getValue())
                            : keepStructure(keyValue.getValue())).build())
                    .toList());
            case ARRAY_VALUE -> array(value.getArrayValue().getValuesList().stream()
                    .filter(ToolCallContent::isStructured)
                    .map(this::keepStructure)
                    .toList());
            default -> value;
        };
    }

    private boolean isStructureKey(KeyValue keyValue) {
        final String key = keyValue.getKey();
        if (ARGUMENTS.equals(key)) {
            return true;
        }
        if (SCALAR_KEYS.contains(key)) {
            return !isStructured(keyValue.getValue());
        }
        return CONTAINER_KEYS.contains(key) && isStructured(keyValue.getValue());
    }

    private static boolean containsToolCall(AnyValue value) {
        return switch (value.getValueCase()) {
            case KVLIST_VALUE -> value.getKvlistValue().getValuesList().stream().anyMatch(keyValue ->
                    (TOOL_CALLS.equals(keyValue.getKey()) && keyValue.getValue().getArrayValue().getValuesCount() > 0)
                            || (TYPE.equals(keyValue.getKey()) && TOOL_CALL_TYPE.equals(keyValue.getValue().getStringValue()))
                            || containsToolCall(keyValue.getValue()));
            case ARRAY_VALUE -> value.getArrayValue().getValuesList().stream().anyMatch(ToolCallContent::containsToolCall);
            default -> false;
        };
    }

    static boolean isStructured(AnyValue value) {
        return value.getValueCase() == KVLIST_VALUE || value.getValueCase() == ARRAY_VALUE;
    }

    private static AnyValue kvList(List<KeyValue> values) {
        return AnyValue.newBuilder().setKvlistValue(KeyValueList.newBuilder().addAllValues(values)).build();
    }

    private static AnyValue array(List<AnyValue> values) {
        return AnyValue.newBuilder().setArrayValue(ArrayValue.newBuilder().addAllValues(values)).build();
    }
}
