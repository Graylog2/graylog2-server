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
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;
import io.opentelemetry.proto.common.v1.AnyValue;
import io.opentelemetry.proto.common.v1.ArrayValue;
import io.opentelemetry.proto.common.v1.KeyValue;
import io.opentelemetry.proto.common.v1.KeyValueList;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static io.opentelemetry.proto.common.v1.AnyValue.ValueCase.ARRAY_VALUE;
import static io.opentelemetry.proto.common.v1.AnyValue.ValueCase.KVLIST_VALUE;
import static io.opentelemetry.proto.common.v1.AnyValue.ValueCase.STRING_VALUE;
import static org.graylog.inputs.agenticai.codec.AgenticAIOtelCodec.CONTENT_REMOVED_MESSAGE;

/**
 * Keeps the tool calls of agent content and removes the rest, for the "Tool calls only" content level.
 * <p>
 * GenAI messages, in the log body of the GenAI events ({@code gen_ai.assistant.message}, {@code gen_ai.choice}) or in
 * the {@code gen_ai.input.messages} and {@code gen_ai.output.messages} attributes, are reduced to their structure and
 * tool calls: an allowlist keeps the keys that describe a message or a tool call and drops everything else, text
 * included. Messages sent as a JSON string, as GitHub Copilot does, are reduced the same way and stay a JSON string.
 * <p>
 * Tool arguments lose the keys that hold the contents of the files an agent writes or edits, and patches, as Codex's
 * {@code apply_patch} sends them, lose their hunks but keep the lines that name the files.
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
     * Keys of tool arguments that hold file contents: Claude Code's Write ({@code content}), Edit and MultiEdit
     * ({@code old_string}, {@code new_string}) and NotebookEdit ({@code new_source}), and GitHub Copilot's
     * create_file ({@code content}), replace_string_in_file ({@code oldString}, {@code newString}),
     * insert_edit_into_file ({@code code}) and edit_notebook_file ({@code newCode}).
     */
    static final Set<String> FILE_CONTENT_KEYS = Set.of(
            "content",
            "old_string",
            "new_string",
            "oldString",
            "newString",
            "new_source",
            "code",
            "newCode");

    /**
     * The first line of a patch in the format of Codex's {@code apply_patch} tool, which GitHub Copilot uses too.
     */
    static final String PATCH_BEGIN = "*** Begin Patch";
    private static final String PATCH_END = "*** End Patch";
    /**
     * The prefix of the lines of a patch that name the files, e.g. {@code *** Update File: src/a.txt}.
     */
    private static final String PATCH_HEADER_PREFIX = "*** ";

    private final ObjectMapper objectMapper;

    ToolCallContent(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Reduces GenAI messages, structured or a JSON string, to their tool calls.
     *
     * @return the reduced messages, or empty if they hold no tool call
     */
    Optional<AnyValue> keepToolCalls(AnyValue messages) {
        if (messages.getValueCase() == STRING_VALUE) {
            return parse(messages.getStringValue())
                    .map(this::toAnyValue)
                    .flatMap(this::keepToolCallsOfStructured)
                    .flatMap(reduced -> write(toJson(reduced)))
                    .map(ToolCallContent::string);
        }
        return keepToolCallsOfStructured(messages);
    }

    private Optional<AnyValue> keepToolCallsOfStructured(AnyValue messages) {
        if (!isStructured(messages)) {
            return Optional.empty();
        }
        final AnyValue reduced = keepStructure(messages);
        return containsToolCall(reduced) ? Optional.of(reduced) : Optional.empty();
    }

    /**
     * Removes file contents from tool arguments, which are structured, a JSON string or a patch. A string that looks
     * like JSON but cannot be parsed is replaced, because it may hold file contents. Any other string is returned
     * unchanged.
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
                    .map(ToolCallContent::string)
                    .orElse(arguments);
            default -> arguments;
        };
    }

    /**
     * @return the string without file contents, or empty if it holds none
     */
    private Optional<String> removeFileContent(String arguments) {
        final Optional<JsonNode> json = parse(arguments);
        if (json.isEmpty()) {
            if (looksLikeJson(arguments)) {
                return Optional.of(CONTENT_REMOVED_MESSAGE);
            }
            final String withoutHunks = removePatchHunks(arguments);
            return withoutHunks.equals(arguments) ? Optional.empty() : Optional.of(withoutHunks);
        }
        if (!removeFileContent(json.get())) {
            return Optional.empty();
        }
        // The arguments did parse, so writing them back only fails in theory. Drop them rather than keep the content.
        return write(json.get()).or(() -> Optional.of(CONTENT_REMOVED_MESSAGE));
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
            for (Map.Entry<String, JsonNode> field : object.properties()) {
                if (field.getValue().isTextual()) {
                    final String text = field.getValue().textValue();
                    final String withoutHunks = removePatchHunks(text);
                    if (!withoutHunks.equals(text)) {
                        field.setValue(TextNode.valueOf(withoutHunks));
                        removed = true;
                    }
                }
            }
        } else if (json instanceof ArrayNode array) {
            for (int i = 0; i < array.size(); i++) {
                if (array.get(i).isTextual()) {
                    final String text = array.get(i).textValue();
                    final String withoutHunks = removePatchHunks(text);
                    if (!withoutHunks.equals(text)) {
                        array.set(i, TextNode.valueOf(withoutHunks));
                        removed = true;
                    }
                }
            }
        }
        for (JsonNode child : json) {
            removed |= removeFileContent(child);
        }
        return removed;
    }

    /**
     * Removes the hunks of the patches in a text and keeps their header lines, which name the added, updated, moved
     * and deleted files. Text outside a patch, e.g. the shell command around a heredoc, is kept.
     */
    static String removePatchHunks(String text) {
        if (!text.contains(PATCH_BEGIN)) {
            return text;
        }
        final List<String> kept = new ArrayList<>();
        boolean inPatch = false;
        for (String line : text.split("\n", -1)) {
            if (!inPatch) {
                kept.add(line);
                inPatch = line.contains(PATCH_BEGIN) && !line.contains(PATCH_END);
            } else if (line.startsWith(PATCH_HEADER_PREFIX)) {
                kept.add(line);
                inPatch = !line.startsWith(PATCH_END);
            }
        }
        return String.join("\n", kept);
    }

    private static boolean looksLikeJson(String value) {
        final String stripped = value.strip();
        return stripped.startsWith("{") || stripped.startsWith("[");
    }

    private Optional<JsonNode> parse(String value) {
        try {
            return Optional.ofNullable(objectMapper.readTree(value)).filter(json -> !json.isMissingNode());
        } catch (JsonProcessingException e) {
            return Optional.empty();
        }
    }

    private Optional<String> write(JsonNode json) {
        try {
            return Optional.of(objectMapper.writeValueAsString(json));
        } catch (JsonProcessingException e) {
            return Optional.empty();
        }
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

    private AnyValue toAnyValue(JsonNode json) {
        if (json.isObject()) {
            final List<KeyValue> values = new ArrayList<>();
            json.properties().forEach(field -> values.add(
                    KeyValue.newBuilder().setKey(field.getKey()).setValue(toAnyValue(field.getValue())).build()));
            return kvList(values);
        }
        if (json.isArray()) {
            final List<AnyValue> values = new ArrayList<>();
            json.forEach(element -> values.add(toAnyValue(element)));
            return array(values);
        }
        if (json.isBoolean()) {
            return AnyValue.newBuilder().setBoolValue(json.booleanValue()).build();
        }
        if (json.isIntegralNumber() && json.canConvertToLong()) {
            return AnyValue.newBuilder().setIntValue(json.longValue()).build();
        }
        if (json.isFloatingPointNumber()) {
            return AnyValue.newBuilder().setDoubleValue(json.doubleValue()).build();
        }
        if (json.isNull()) {
            return AnyValue.getDefaultInstance();
        }
        return string(json.asText());
    }

    private JsonNode toJson(AnyValue value) {
        final JsonNodeFactory nodes = objectMapper.getNodeFactory();
        return switch (value.getValueCase()) {
            case KVLIST_VALUE -> {
                final ObjectNode object = nodes.objectNode();
                value.getKvlistValue().getValuesList().forEach(keyValue ->
                        object.set(keyValue.getKey(), toJson(keyValue.getValue())));
                yield object;
            }
            case ARRAY_VALUE -> {
                final ArrayNode array = nodes.arrayNode();
                value.getArrayValue().getValuesList().forEach(element -> array.add(toJson(element)));
                yield array;
            }
            case STRING_VALUE -> nodes.textNode(value.getStringValue());
            case BOOL_VALUE -> nodes.booleanNode(value.getBoolValue());
            case INT_VALUE -> nodes.numberNode(value.getIntValue());
            case DOUBLE_VALUE -> nodes.numberNode(value.getDoubleValue());
            case BYTES_VALUE -> nodes.textNode(Base64.getEncoder().encodeToString(value.getBytesValue().toByteArray()));
            case VALUE_NOT_SET -> nodes.nullNode();
        };
    }

    private static AnyValue string(String value) {
        return AnyValue.newBuilder().setStringValue(value).build();
    }

    private static AnyValue kvList(List<KeyValue> values) {
        return AnyValue.newBuilder().setKvlistValue(KeyValueList.newBuilder().addAllValues(values)).build();
    }

    private static AnyValue array(List<AnyValue> values) {
        return AnyValue.newBuilder().setArrayValue(ArrayValue.newBuilder().addAllValues(values)).build();
    }
}
