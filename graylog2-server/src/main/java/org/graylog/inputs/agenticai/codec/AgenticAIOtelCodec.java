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
import com.google.inject.assistedinject.Assisted;
import com.google.protobuf.InvalidProtocolBufferException;
import io.opentelemetry.proto.common.v1.AnyValue;
import io.opentelemetry.proto.common.v1.KeyValue;
import io.opentelemetry.proto.logs.v1.LogRecord;
import jakarta.annotation.Nonnull;
import jakarta.inject.Inject;
import org.graylog.inputs.otel.OTelJournal;
import org.graylog.inputs.otel.codec.OTelLogsCodec;
import org.graylog2.plugin.Message;
import org.graylog2.plugin.configuration.Configuration;
import org.graylog2.plugin.configuration.ConfigurationException;
import org.graylog2.plugin.configuration.ConfigurationRequest;
import org.graylog2.plugin.configuration.fields.ConfigurationField;
import org.graylog2.plugin.configuration.fields.DropdownField;
import org.graylog2.plugin.inputs.annotations.ConfigClass;
import org.graylog2.plugin.inputs.annotations.FactoryClass;
import org.graylog2.plugin.inputs.codecs.AbstractCodec;
import org.graylog2.plugin.inputs.codecs.Codec;
import org.graylog2.plugin.inputs.codecs.CodecAggregator;
import org.graylog2.plugin.inputs.failure.InputProcessingException;
import org.graylog2.plugin.journal.RawMessage;
import org.graylog2.shared.utilities.ExceptionUtils;

import java.util.Optional;

import static io.opentelemetry.proto.common.v1.AnyValue.ValueCase.STRING_VALUE;
import static org.apache.commons.lang3.StringUtils.isNotBlank;
import static org.graylog.inputs.agenticai.codec.ContentAttributes.MESSAGES;
import static org.graylog.inputs.agenticai.codec.ContentAttributes.TOOL_ARGUMENTS;
import static org.graylog.inputs.agenticai.codec.ToolCallContent.isStructured;
import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Decodes the OpenTelemetry logs of AI coding agents like the OpenTelemetry codec does, after removing the content the
 * configured {@link ContentLevel} does not keep. Parsing and normalizing the agents' events is left to Illuminate.
 */
public class AgenticAIOtelCodec implements Codec {
    public static final String NAME = "AgenticAIOtel";

    static final String CK_CONTENT_LEVEL = "content_level";
    static final String EVENT_NAME_ATTRIBUTE = "event.name";
    static final String CONTENT_REMOVED_MESSAGE = "content removed";

    private final Configuration configuration;
    private final OTelLogsCodec logsCodec;
    private final ContentLevel contentLevel;
    private final ToolCallContent toolCallContent;

    @Inject
    public AgenticAIOtelCodec(@Assisted Configuration configuration, OTelLogsCodec logsCodec,
                              ObjectMapper objectMapper) {
        this.configuration = configuration;
        this.logsCodec = logsCodec;
        this.toolCallContent = new ToolCallContent(objectMapper);
        this.contentLevel = ContentLevel.fromValue(configuration.getString(CK_CONTENT_LEVEL));
    }

    @FactoryClass
    public interface Factory extends AbstractCodec.Factory<AgenticAIOtelCodec> {
        @Override
        AgenticAIOtelCodec create(Configuration configuration);

        @Override
        Codec.Config getConfig();

        @Override
        Codec.Descriptor getDescriptor();
    }

    @ConfigClass
    public static class Config extends AbstractCodec.Config {

        @Override
        public ConfigurationRequest getRequestedConfiguration() {
            // Like the OpenTelemetry codec: the source override, no charset override.
            final ConfigurationRequest cr = new ConfigurationRequest();
            cr.addField(super.getRequestedConfiguration().getField(CK_OVERRIDE_SOURCE));
            cr.addField(new DropdownField(
                    CK_CONTENT_LEVEL,
                    "Content",
                    ContentLevel.DEFAULT.value(),
                    ContentLevel.choices(),
                    "Which content of the agents' events is stored. \"Keep everything\" stores prompts, responses, " +
                            "tool arguments and tool output. \"Tool calls only\" drops prompts, responses and tool " +
                            "output and keeps the tool calls, such as command lines and file paths, that the " +
                            "security detections need, without the contents of files the agent writes. \"Metadata only\" also drops tool arguments and error " +
                            "messages. Content is removed before messages are indexed, so the on-disk message " +
                            "journal still holds it until journal retention ends. A changed level only applies to " +
                            "messages received after the change. Agents only send the content their telemetry " +
                            "settings enable.",
                    ConfigurationField.Optional.NOT_OPTIONAL));

            return cr;
        }
    }

    /**
     * Rejects a content level that is not one of the {@link ContentLevel#choices()}. The configuration check of a
     * dropdown field only checks that a value is set, and the codec would run an unknown level as "Metadata only".
     */
    public static void checkConfiguration(Configuration configuration) throws ConfigurationException {
        final String value = configuration.getString(CK_CONTENT_LEVEL);
        if (value != null && !ContentLevel.choices().containsKey(value)) {
            throw new ConfigurationException(f("Unknown content level \"%s\". \"Content\" must be one of: %s.",
                    value, String.join(", ", ContentLevel.choices().values())));
        }
    }

    @Override
    public Optional<Message> decodeSafe(@Nonnull RawMessage rawMessage) {
        final OTelJournal.Record journalRecord;
        try {
            journalRecord = OTelJournal.Record.parseFrom(rawMessage.getPayload());
        } catch (InvalidProtocolBufferException e) {
            throw InputProcessingException.create(
                    "Error parsing Agentic AI OpenTelemetry message", ExceptionUtils.getRootCause(e), rawMessage);
        }

        return switch (journalRecord.getPayloadCase()) {
            case LOG -> logsCodec.decode(removeContent(journalRecord.getLog()), rawMessage.getTimestamp(),
                    rawMessage.getRemoteAddress());
            case PAYLOAD_NOT_SET -> throw InputProcessingException.create(
                    "Error handling Agentic AI OpenTelemetry message. No payload set.", rawMessage);
        };
    }

    /**
     * Removes the content the content level drops. A map or array body holds GenAI messages: it is reduced to its tool
     * calls if the level keeps them, otherwise it is replaced by the event name, so that the message keeps a text.
     */
    OTelJournal.Log removeContent(OTelJournal.Log log) {
        if (contentLevel == ContentLevel.ALL) {
            return log;
        }
        final LogRecord logRecord = log.getLogRecord();
        final LogRecord.Builder filtered = logRecord.toBuilder().clearAttributes();
        logRecord.getAttributesList().stream()
                .map(this::removeContent)
                .flatMap(Optional::stream)
                .forEach(filtered::addAttributes);
        if (contentLevel.dropsStructuredBody() && isStructured(logRecord.getBody())) {
            filtered.setBody(keepToolCalls(logRecord.getBody())
                    .orElseGet(() -> AnyValue.newBuilder().setStringValue(eventName(logRecord)).build()));
        }
        return log.toBuilder().setLogRecord(filtered).build();
    }

    private Optional<KeyValue> removeContent(KeyValue attribute) {
        final String key = attribute.getKey();
        if (MESSAGES.contains(key)) {
            return keepToolCalls(attribute.getValue()).map(messages -> attribute.toBuilder().setValue(messages).build());
        }
        if (contentLevel.dropsAttribute(key)) {
            return Optional.empty();
        }
        if (contentLevel.keepsToolCalls() && TOOL_ARGUMENTS.contains(key)) {
            return Optional.of(attribute.toBuilder()
                    .setValue(toolCallContent.removeFileContent(attribute.getValue()))
                    .build());
        }
        return Optional.of(attribute);
    }

    private Optional<AnyValue> keepToolCalls(AnyValue messages) {
        return contentLevel.keepsToolCalls() ? toolCallContent.keepToolCalls(messages) : Optional.empty();
    }

    private static String eventName(LogRecord logRecord) {
        if (isNotBlank(logRecord.getEventName())) {
            return logRecord.getEventName();
        }
        return logRecord.getAttributesList().stream()
                .filter(attribute -> EVENT_NAME_ATTRIBUTE.equals(attribute.getKey()))
                .map(KeyValue::getValue)
                .filter(value -> value.getValueCase() == STRING_VALUE && isNotBlank(value.getStringValue()))
                .map(AnyValue::getStringValue)
                .findFirst()
                .orElse(CONTENT_REMOVED_MESSAGE);
    }

    @Override
    public CodecAggregator getAggregator() {
        return null;
    }

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    public @Nonnull Configuration getConfiguration() {
        return configuration;
    }
}
