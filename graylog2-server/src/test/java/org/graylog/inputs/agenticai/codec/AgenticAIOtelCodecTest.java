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

import io.opentelemetry.proto.common.v1.AnyValue;
import io.opentelemetry.proto.common.v1.KeyValue;
import io.opentelemetry.proto.common.v1.KeyValueList;
import io.opentelemetry.proto.logs.v1.LogRecord;
import org.graylog.inputs.otel.OTelJournal;
import org.graylog.inputs.otel.codec.OTelLogsCodec;
import org.graylog.inputs.otel.codec.OTelTypeConverter;
import org.graylog2.plugin.Message;
import org.graylog2.plugin.TestMessageFactory;
import org.graylog2.plugin.configuration.Configuration;
import org.graylog2.plugin.configuration.fields.DropdownField;
import org.graylog2.plugin.journal.RawMessage;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.graylog.inputs.agenticai.codec.AgenticAIOtelCodec.CK_CONTENT_LEVEL;
import static org.graylog.inputs.agenticai.codec.AgenticAIOtelCodec.CONTENT_REMOVED_MESSAGE;

class AgenticAIOtelCodecTest {
    private static final String PROMPT = "otel_attributes_prompt";
    private static final String TOOL_PARAMETERS = "otel_attributes_tool_parameters";
    private static final String TOOL_OUTPUT = "otel_attributes_output";
    private static final String ERROR = "otel_attributes_error";
    private static final String SESSION_ID = "otel_attributes_session_id";

    private final OTelLogsCodec logsCodec = new OTelLogsCodec(new TestMessageFactory(),
            new OTelTypeConverter(new ObjectMapperProvider().get()));

    @Test
    void defaultsToToolCallsOnly() {
        final Message message = decode(null, claudeCodeToolResult());

        assertThat(message.getFieldNames())
                .contains(TOOL_PARAMETERS, ERROR, SESSION_ID)
                .doesNotContain(PROMPT, TOOL_OUTPUT);
    }

    @Test
    void keepsEverything() {
        final Message message = decode("all", claudeCodeToolResult());

        assertThat(message.getFieldNames()).contains(PROMPT, TOOL_PARAMETERS, TOOL_OUTPUT, ERROR, SESSION_ID);
        assertThat(message.getMessage()).isEqualTo("claude_code.tool_result");
    }

    @Test
    void keepsToolArgumentsAndErrorsForToolCallsOnly() {
        final Message message = decode("tool_calls", claudeCodeToolResult());

        assertThat(message.getFieldNames())
                .contains(TOOL_PARAMETERS, ERROR, SESSION_ID)
                .doesNotContain(PROMPT, TOOL_OUTPUT);
        assertThat(message.getField(TOOL_PARAMETERS)).isEqualTo("{\"bash_command\":\"ls -la\"}");
        assertThat(message.getMessage()).isEqualTo("claude_code.tool_result");
    }

    @Test
    void keepsOnlyMetadataForMetadataOnly() {
        final Message message = decode("metadata", claudeCodeToolResult());

        assertThat(message.getFieldNames())
                .contains(SESSION_ID)
                .doesNotContain(PROMPT, TOOL_PARAMETERS, TOOL_OUTPUT, ERROR);
    }

    @Test
    void treatsAnUnknownLevelAsMetadataOnly() {
        final Message message = decode("everything-please", claudeCodeToolResult());

        assertThat(message.getFieldNames())
                .contains(SESSION_ID)
                .doesNotContain(PROMPT, TOOL_PARAMETERS, TOOL_OUTPUT, ERROR);
    }

    @Test
    void removesNestedValuesOfDroppedAttributes() {
        final LogRecord logRecord = LogRecord.newBuilder()
                .setBody(string("gen_ai.client.inference.operation.details"))
                .addAttributes(attribute("gen_ai.input.messages", AnyValue.newBuilder()
                        .setKvlistValue(KeyValueList.newBuilder().addValues(attribute("content", string("secret"))))
                        .build()))
                .addAttributes(attribute("gen_ai.request.model", string("claude-opus-5-5")))
                .build();

        final Message message = decode("tool_calls", logRecord);

        assertThat(message.getFieldNames())
                .contains("otel_attributes_gen_ai_request_model")
                .noneMatch(field -> field.startsWith("otel_attributes_gen_ai_input_messages"));
    }

    @Test
    void removesDeprecatedGenAIContentAttributes() {
        final LogRecord logRecord = LogRecord.newBuilder()
                .setBody(string("gen_ai.content"))
                .addAttributes(attribute("gen_ai.prompt", string("secret prompt")))
                .addAttributes(attribute("gen_ai.completion", string("secret completion")))
                .addAttributes(attribute("gen_ai.prompt.0.content", string("secret prompt")))
                .addAttributes(attribute("gen_ai.completion.0.content", string("secret completion")))
                .addAttributes(attribute("gen_ai.request.model", string("claude-opus-5-5")))
                .build();

        assertThat(decode("tool_calls", logRecord).getFieldNames())
                .contains("otel_attributes_gen_ai_request_model")
                .noneMatch(field -> field.startsWith("otel_attributes_gen_ai_prompt")
                        || field.startsWith("otel_attributes_gen_ai_completion"));
        assertThat(decode("all", logRecord).getFieldNames())
                .contains("otel_attributes_gen_ai_prompt", "otel_attributes_gen_ai_completion_0_content");
    }

    @Test
    void replacesAStructuredBodyWithTheEventName() {
        final LogRecord logRecord = LogRecord.newBuilder()
                .setEventName("gen_ai.user.message")
                .setBody(AnyValue.newBuilder()
                        .setKvlistValue(KeyValueList.newBuilder().addValues(attribute("content", string("secret")))))
                .build();

        assertThat(decode("tool_calls", logRecord).getMessage()).isEqualTo("gen_ai.user.message");
        assertThat(decode("metadata", logRecord).getMessage()).isEqualTo("gen_ai.user.message");
        assertThat(decode("all", logRecord).getMessage()).contains("secret");
    }

    @Test
    void replacesAStructuredBodyWithTheEventNameAttribute() {
        final LogRecord logRecord = LogRecord.newBuilder()
                .setBody(AnyValue.newBuilder()
                        .setKvlistValue(KeyValueList.newBuilder().addValues(attribute("content", string("secret")))))
                .addAttributes(attribute("event.name", string("gen_ai.assistant.message")))
                .build();

        assertThat(decode("tool_calls", logRecord).getMessage()).isEqualTo("gen_ai.assistant.message");
    }

    @Test
    void replacesAStructuredBodyWithoutEventName() {
        final LogRecord logRecord = LogRecord.newBuilder()
                .setBody(AnyValue.newBuilder()
                        .setKvlistValue(KeyValueList.newBuilder().addValues(attribute("content", string("secret")))))
                .build();

        assertThat(decode("tool_calls", logRecord).getMessage()).isEqualTo(CONTENT_REMOVED_MESSAGE);
    }

    @Test
    void offersTheContentLevelsWithToolCallsOnlyAsDefault() {
        final var field = new AgenticAIOtelCodec.Config().getRequestedConfiguration().getField(CK_CONTENT_LEVEL);

        assertThat(field).isInstanceOf(DropdownField.class);
        assertThat(field.getDefaultValue()).isEqualTo("tool_calls");
        assertThat(((DropdownField) field).getAdditionalInformation().get("values"))
                .isEqualTo(Map.of("all", "Keep everything", "tool_calls", "Tool calls only", "metadata", "Metadata only"));
    }

    private Message decode(String contentLevel, LogRecord logRecord) {
        final Map<String, Object> config = new HashMap<>();
        if (contentLevel != null) {
            config.put(CK_CONTENT_LEVEL, contentLevel);
        }
        final var codec = new AgenticAIOtelCodec(new Configuration(config), logsCodec);
        final var journalRecord = OTelJournal.Record.newBuilder()
                .setLog(OTelJournal.Log.newBuilder().setLogRecord(logRecord))
                .build();

        return codec.decodeSafe(new RawMessage(journalRecord.toByteArray())).orElseThrow();
    }

    private static LogRecord claudeCodeToolResult() {
        return LogRecord.newBuilder()
                .setBody(string("claude_code.tool_result"))
                .addAttributes(attribute("session.id", string("4b1e3c")))
                .addAttributes(attribute("prompt", string("delete my files")))
                .addAttributes(attribute("tool_parameters", string("{\"bash_command\":\"ls -la\"}")))
                .addAttributes(attribute("output", string("total 0")))
                .addAttributes(attribute("error", string("permission denied")))
                .build();
    }

    private static KeyValue attribute(String key, AnyValue value) {
        return KeyValue.newBuilder().setKey(key).setValue(value).build();
    }

    private static AnyValue string(String value) {
        return AnyValue.newBuilder().setStringValue(value).build();
    }
}
