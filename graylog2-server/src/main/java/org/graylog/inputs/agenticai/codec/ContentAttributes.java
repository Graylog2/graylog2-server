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

import java.util.Set;
import java.util.stream.Stream;

import static java.util.stream.Collectors.toUnmodifiableSet;

/**
 * The OTLP log record attributes of AI coding agents that carry content rather than metadata, grouped by what they
 * hold. The keys cover the content attributes of Claude Code and Codex and the opt-in content attributes of the
 * OpenTelemetry GenAI semantic conventions. An agent may carry content in other attributes.
 */
final class ContentAttributes {
    /**
     * Prompts, model responses and system instructions.
     */
    static final Set<String> CONVERSATION = Set.of(
            "prompt",
            "prompt_text",
            "user_prompt",
            "response",
            "response.model_output",
            "new_context",
            "system_reminders",
            "system_prompt_preview",
            "user_system_prompt",
            "gen_ai.input.messages",
            "gen_ai.output.messages",
            "gen_ai.system_instructions",
            // Claude Code's opt-in api_request_body and api_response_body events: whole API requests and responses,
            // with the system prompt, prompts, responses, tool calls and tool results.
            "body",
            // Deprecated GenAI semantic conventions, still used by many instrumentations.
            "gen_ai.prompt",
            "gen_ai.completion");

    /**
     * GenAI messages, which hold the tool calls of the model next to prompts and responses.
     */
    static final Set<String> MESSAGES = Set.of(
            "gen_ai.input.messages",
            "gen_ai.output.messages");

    /**
     * Key prefixes of prompts and model responses that are flattened into one attribute per message, e.g.
     * {@code gen_ai.prompt.0.content} in the deprecated GenAI semantic conventions.
     */
    static final Set<String> CONVERSATION_PREFIXES = Set.of(
            "gen_ai.prompt.",
            "gen_ai.completion.");

    /**
     * The output of tool calls, e.g. the contents of a file that was read.
     */
    static final Set<String> TOOL_OUTPUT = Set.of(
            "output",
            "gen_ai.tool.call.result");

    /**
     * The arguments of tool calls, which hold the command lines and file paths.
     */
    static final Set<String> TOOL_ARGUMENTS = Set.of(
            "tool_parameters",
            "tool_input",
            "arguments",
            "gen_ai.tool.call.arguments");

    /**
     * Error messages, which may quote content.
     */
    static final Set<String> ERRORS = Set.of(
            "error",
            "error.message");

    private ContentAttributes() {
    }

    @SafeVarargs
    static Set<String> union(Set<String>... groups) {
        return Stream.of(groups).flatMap(Set::stream).collect(toUnmodifiableSet());
    }
}
