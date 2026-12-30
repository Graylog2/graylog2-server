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
package org.graylog.events.fields.providers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.NamedType;
import com.floreysoft.jmte.Engine;
import com.google.common.collect.ImmutableMap;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Configurator;
import org.apache.logging.log4j.core.config.Property;
import org.graylog.events.event.EventWithContext;
import org.graylog.events.event.TestEvent;
import org.graylog.events.fields.FieldValue;
import org.graylog.events.fields.FieldValueType;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.joda.time.DateTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

public class TemplateFieldValueProviderTest extends FieldValueProviderTest {
    private final ObjectMapper objectMapper = createObjectMapper();

    private Logger logger;
    private Level originalLevel;
    private CapturingAppender appender;

    @BeforeEach
    void captureLogOutput() {
        appender = new CapturingAppender();
        appender.start();
        logger = (Logger) LogManager.getLogger(TemplateFieldValueProvider.class);
        originalLevel = logger.getLevel();
        logger.addAppender(appender);
        Configurator.setLevel(TemplateFieldValueProvider.class.getName(), Level.TRACE);
    }

    @AfterEach
    void releaseLogOutput() {
        logger.removeAppender(appender);
        appender.stop();
        Configurator.setLevel(TemplateFieldValueProvider.class.getName(), originalLevel);
    }

    private static ObjectMapper createObjectMapper() {
        final ObjectMapper mapper = new ObjectMapperProvider().get();
        mapper.registerSubtypes(new NamedType(TemplateFieldValueProvider.Config.class, TemplateFieldValueProvider.Config.TYPE_NAME));
        return mapper;
    }

    private TemplateFieldValueProvider.Config readConfig(String json) throws Exception {
        return (TemplateFieldValueProvider.Config) objectMapper.readValue(json, FieldValueProvider.Config.class);
    }

    private TemplateFieldValueProvider newTemplate(String template, boolean requireValues, boolean excludeEmptyFields) {
        return new TemplateFieldValueProvider(TemplateFieldValueProvider.Config.builder()
                .template(template)
                .requireValues(requireValues)
                .excludeEmptyFields(excludeEmptyFields)
                .build(), Engine.createEngine());
    }

    private TemplateFieldValueProvider newTemplate(String template, boolean requireValues) {
        return newTemplate(template, requireValues, true);
    }

    private TemplateFieldValueProvider newTemplate(String template) {
        return newTemplate(template, false);
    }

    @Test
    public void templateWithMessageContext() {
        final TestEvent event = new TestEvent();
        final EventWithContext eventWithContext = EventWithContext.create(event, newMessage(ImmutableMap.of("hello", "world")));

        final FieldValue fieldValue = newTemplate("hello: ${source.hello}").doGet("test", eventWithContext);

        assertThat(fieldValue.value()).isEqualTo("hello: world");
    }

    @Test
    public void templateWithEventContext() {
        final TestEvent event = new TestEvent();
        final TestEvent eventContext = new TestEvent();

        eventContext.setField("hello", FieldValue.string("event"));

        final EventWithContext eventWithContext = EventWithContext.create(event, eventContext);

        final FieldValue fieldValue = newTemplate("hello: ${source.hello}").doGet("test", eventWithContext);

        assertThat(fieldValue.value()).isEqualTo("hello: event");
    }

    @Test
    public void templateWithError() {
        final TestEvent event = new TestEvent();
        final EventWithContext eventWithContext = EventWithContext.create(event, newMessage(ImmutableMap.of("hello", "world")));

        final FieldValue fieldValue = newTemplate("hello: ${source.yolo}", true).doGet("test", eventWithContext);

        assertThat(fieldValue.dataType()).isEqualTo(FieldValueType.ERROR);
    }

    @Test
    public void templateWithSyntaxError() {
        final TestEvent event = new TestEvent();
        final EventWithContext eventWithContext = EventWithContext.create(event, newMessage(ImmutableMap.of("hello", "world")));

        final FieldValue fieldValue = newTemplate("hello: ${source.hello").doGet("test", eventWithContext);

        assertThat(fieldValue.dataType()).isEqualTo(FieldValueType.ERROR);
    }

    @Test
    @Disabled("template engine doesn't support expressions")
    public void templateCalculation() {
        final TestEvent event = new TestEvent();
        final EventWithContext eventWithContext = EventWithContext.create(event, newMessage(ImmutableMap.of("bytes", 1024)));

        final FieldValue fieldValue = newTemplate("${source.bytes / 1024}").doGet("test", eventWithContext);

        assertThat(fieldValue.value()).isEqualTo("1");
    }

    @Test
    public void templateNumberFormatting() {
        final TestEvent event = new TestEvent();
        final EventWithContext eventWithContext = EventWithContext.create(event, newMessage(ImmutableMap.of("count", 10241234, "avg", 1024.42)));

        final FieldValue fieldValue = newTemplate("count: ${source.count} avg: ${source.avg}").doGet("test", eventWithContext);

        assertThat(fieldValue.value()).isEqualTo("count: 10241234 avg: 1024.42");
    }

    @Test
    public void templateDateFormatting() {
        final TestEvent event = new TestEvent();
        final EventWithContext eventWithContext = EventWithContext.create(event, newMessage(ImmutableMap.of("timestamp", DateTime.parse("2019-07-02T12:21:00.123Z"))));

        final FieldValue fieldValue = newTemplate("timestamp: ${source.timestamp}").doGet("test", eventWithContext);

        assertThat(fieldValue.value()).isEqualTo("timestamp: 2019-07-02T12:21:00.123Z");
    }

    @Test
    public void templateBooleanFormatting() {
        final TestEvent event = new TestEvent();
        final EventWithContext eventWithContext = EventWithContext.create(event, newMessage(ImmutableMap.of("success", true)));

        final FieldValue fieldValue = newTemplate("success: ${source.success}").doGet("test", eventWithContext);

        assertThat(fieldValue.value()).isEqualTo("success: true");
    }

    @Test
    public void excludeEmptyFieldsDefaultsToTrue() {
        final TemplateFieldValueProvider.Config config = TemplateFieldValueProvider.Config.builder()
                .template("${source.hello}")
                .build();

        assertThat(config.excludeEmptyFields()).isTrue();
    }

    @Test
    public void requireValuesForcesExcludeEmptyFieldsOn() {
        final TemplateFieldValueProvider.Config config = TemplateFieldValueProvider.Config.builder()
                .template("${source.hello}")
                .excludeEmptyFields(false)
                .requireValues(true)
                .build();

        assertThat(config.excludeEmptyFields()).isTrue();
    }

    @Test
    public void requireValuesForcesExcludeEmptyFieldsOnRegardlessOfSetterOrder() {
        final TemplateFieldValueProvider.Config config = TemplateFieldValueProvider.Config.builder()
                .template("${source.hello}")
                .requireValues(true)
                .excludeEmptyFields(false)
                .build();

        assertThat(config.excludeEmptyFields()).isTrue();
    }

    @Test
    public void deserializationNormalizesTheInvalidCombination() throws Exception {
        final TemplateFieldValueProvider.Config config = readConfig(
                "{\"type\":\"template-v1\",\"template\":\"${source.hello}\",\"require_values\":true,\"exclude_empty_fields\":false}");

        assertThat(config.requireValues()).isTrue();
        assertThat(config.excludeEmptyFields()).isTrue();
    }

    @Test
    public void deserializationDefaultsExcludeEmptyFieldsToTrueWhenAbsent() throws Exception {
        // This is the on-disk shape of an event definition that has not been migrated yet.
        final TemplateFieldValueProvider.Config config = readConfig(
                "{\"type\":\"template-v1\",\"template\":\"${source.hello}\",\"require_values\":false}");

        assertThat(config.excludeEmptyFields()).isTrue();
    }

    @Test
    public void serializationRoundTripPreservesExcludeEmptyFields() throws Exception {
        final TemplateFieldValueProvider.Config config = TemplateFieldValueProvider.Config.builder()
                .template("${source.hello}")
                .excludeEmptyFields(false)
                .build();

        final String json = objectMapper.writeValueAsString(config);

        assertThat(json).contains("exclude_empty_fields");
        assertThat(readConfig(json)).isEqualTo(config);
    }

    @Test
    public void toBuilderRoundTripPreservesExcludeEmptyFields() throws Exception {
        final TemplateFieldValueProvider.Config config = TemplateFieldValueProvider.Config.builder()
                .template("${source.hello}")
                .excludeEmptyFields(false)
                .build();

        assertThat(config.toBuilder().build()).isEqualTo(config);
    }

    @Test
    public void emptyTemplateIsExcludedWhenExcludeEmptyFieldsIsOn() {
        final TestEvent event = new TestEvent();
        final EventWithContext eventWithContext = EventWithContext.create(event, newMessage(ImmutableMap.of("hello", "world")));

        final FieldValue fieldValue = newTemplate("${source.missing}", false, true).doGet("test", eventWithContext);

        assertThat(fieldValue.isAbsent()).isTrue();
    }

    @Test
    public void emptyTemplateIsIncludedWhenExcludeEmptyFieldsIsOff() {
        final TestEvent event = new TestEvent();
        final EventWithContext eventWithContext = EventWithContext.create(event, newMessage(ImmutableMap.of("hello", "world")));

        final FieldValue fieldValue = newTemplate("${source.missing}", false, false).doGet("test", eventWithContext);

        assertThat(fieldValue.isAbsent()).isFalse();
        assertThat(fieldValue.dataType()).isEqualTo(FieldValueType.STRING);
        assertThat(fieldValue.value()).isEmpty();
    }

    @Test
    public void nonEmptyTemplateIsIncludedWhenExcludeEmptyFieldsIsOn() {
        final TestEvent event = new TestEvent();
        final EventWithContext eventWithContext = EventWithContext.create(event, newMessage(ImmutableMap.of("hello", "world")));

        final FieldValue fieldValue = newTemplate("${source.hello}", false, true).doGet("test", eventWithContext);

        assertThat(fieldValue.isAbsent()).isFalse();
        assertThat(fieldValue.value()).isEqualTo("world");
    }

    @Test
    public void templateWithLiteralsIsIncludedEvenWhenAllVariablesAreMissing() {
        final TestEvent event = new TestEvent();
        final EventWithContext eventWithContext = EventWithContext.create(event, newMessage(ImmutableMap.of("hello", "world")));

        final FieldValue fieldValue = newTemplate("${source.a} - ${source.b}", false, true).doGet("test", eventWithContext);

        assertThat(fieldValue.isAbsent()).isFalse();
        assertThat(fieldValue.value()).isEqualTo(" - ");
    }

    @Test
    public void syntaxErrorStillReturnsErrorWhenExcludeEmptyFieldsIsOn() {
        final TestEvent event = new TestEvent();
        final EventWithContext eventWithContext = EventWithContext.create(event, newMessage(ImmutableMap.of("hello", "world")));

        final FieldValue fieldValue = newTemplate("hello: ${source.hello", false, true).doGet("test", eventWithContext);

        assertThat(fieldValue.dataType()).isEqualTo(FieldValueType.ERROR);
        assertThat(fieldValue.isAbsent()).isFalse();
    }

    @Test
    public void missingRequiredValueReturnsErrorAndLogsOneWarning() {
        final TestEvent event = new TestEvent();
        final EventWithContext eventWithContext = EventWithContext.create(event, newMessage(ImmutableMap.of("hello", "world")));

        final FieldValue fieldValue = newTemplate("${source.user_name}", true).doGet("user", eventWithContext);

        assertThat(fieldValue.dataType()).isEqualTo(FieldValueType.ERROR);
        assertThat(appender.events).hasSize(1);
        final LogEvent logEvent = appender.events.get(0);
        assertThat(logEvent.getLevel()).isEqualTo(Level.WARN);
        assertThat(logEvent.getMessage().getFormattedMessage())
                .isEqualTo("No value found for variable(s) [source.user_name] in template \"${source.user_name}\" of event field \"user\"");
    }

    @Test
    public void severalMissingRequiredValuesReturnErrorAndLogOneWarning() {
        final TestEvent event = new TestEvent();
        final EventWithContext eventWithContext = EventWithContext.create(event, newMessage(ImmutableMap.of("hello", "world")));

        final FieldValue fieldValue = newTemplate("${source.a} - ${source.hello} - ${source.b}", true).doGet("combined", eventWithContext);

        assertThat(fieldValue.dataType()).isEqualTo(FieldValueType.ERROR);
        assertThat(appender.events).hasSize(1);
        final LogEvent logEvent = appender.events.get(0);
        assertThat(logEvent.getLevel()).isEqualTo(Level.WARN);
        assertThat(logEvent.getMessage().getFormattedMessage())
                .isEqualTo("No value found for variable(s) [source.a, source.b] in template \"${source.a} - ${source.hello} - ${source.b}\" of event field \"combined\"");
    }

    @Test
    public void missingRequiredValueUsedTwiceIsListedOnce() {
        final TestEvent event = new TestEvent();
        final EventWithContext eventWithContext = EventWithContext.create(event, newMessage(ImmutableMap.of("hello", "world")));

        final FieldValue fieldValue = newTemplate("${source.a} - ${source.b} - ${source.a}", true).doGet("repeated", eventWithContext);

        assertThat(fieldValue.dataType()).isEqualTo(FieldValueType.ERROR);
        assertThat(appender.events).hasSize(1);
        assertThat(appender.events.get(0).getMessage().getFormattedMessage())
                .isEqualTo("No value found for variable(s) [source.a, source.b] in template \"${source.a} - ${source.b} - ${source.a}\" of event field \"repeated\"");
    }

    @Test
    public void invalidTemplateReturnsErrorAndLogsAnError() {
        final TestEvent event = new TestEvent();
        final EventWithContext eventWithContext = EventWithContext.create(event, newMessage(ImmutableMap.of("hello", "world")));

        final FieldValue fieldValue = newTemplate("hello: ${source.hello", true).doGet("test", eventWithContext);

        assertThat(fieldValue.dataType()).isEqualTo(FieldValueType.ERROR);
        assertThat(appender.events).hasSize(1);
        assertThat(appender.events.get(0).getLevel()).isEqualTo(Level.ERROR);
    }

    private static final class CapturingAppender extends AbstractAppender {
        private final List<LogEvent> events = new ArrayList<>();

        private CapturingAppender() {
            super("capturing", null, null, true, Property.EMPTY_ARRAY);
        }

        @Override
        public void append(LogEvent event) {
            events.add(event.toImmutable());
        }
    }
}
